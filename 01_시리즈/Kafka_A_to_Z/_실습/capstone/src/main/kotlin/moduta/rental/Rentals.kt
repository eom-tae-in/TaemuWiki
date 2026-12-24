package moduta.rental

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import moduta.contract.*
import org.springframework.context.annotation.Profile
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class Rent(val tenantId: String, val userId: String, val bikeId: String, val seenVersion: Long)
data class Rented(val rideId: String, val bikeVersion: Long, val again: Boolean)
data class Returned(val eventId: String, val returnedAt: Instant, val bikeVersion: Long, val again: Boolean)
class BikeGone(val now: Long?) : RuntimeException("그 사이 바뀐 자전거예요. 지금 버전 $now")
class NoSuchRide(ride: String) : RuntimeException("없는 대여예요: $ride")

/** 자전거와 대여의 원본. 바꾸는 일과 "바뀌었어요"라는 편지를 DB 트랜잭션 하나에 적어요. */
@Service
@Profile("rental")
class Rentals(private val db: JdbcClient) {

    // #region rent
    /** 손님이 본 그 버전일 때만 빌려줘요. 지도가 낡았으면 여기서 걸려요. */
    @Transactional
    fun rent(r: Rent, requestId: String, trace: String): Rented {
        already(r.tenantId, requestId)?.let { return it }    // 같은 요청을 또 눌렀어요
        val (ride, version) = db.sql("""
            UPDATE bike SET state = 'IN_USE', version = version + 1,
                   ride_id = 'R' || nextval('ride_' || lower(tenant_id))
            WHERE tenant_id = ? AND bike_id = ?
              AND state = 'AVAILABLE' AND version = ?
            RETURNING ride_id, version""")
            .params(r.tenantId, r.bikeId, r.seenVersion)
            .query { row, _ -> row.getString(1) to row.getLong(2) }.optional()
            .orElse(null)
            ?: return already(r.tenantId, requestId)         // 같은 요청이 방금 먼저 끝났어요
                ?: throw BikeGone(versionOf(r.tenantId, r.bikeId))
        db.sql("""
            INSERT INTO ride(tenant_id, ride_id, request_id, user_id, bike_id,
                             rented_version) VALUES (?, ?, ?, ?, ?, ?)""")
            .params(r.tenantId, ride, requestId, r.userId, r.bikeId, version)
            .update()
        put(BikeChanged(r.tenantId, r.bikeId, version, "IN_USE", ride), trace)
        return Rented(ride, version, again = false)
    }
    // #endregion

    // #region giveBack
    /** 반납. 대여, 자전거, 편지 두 통이 함께 남거나 함께 없어져요. */
    @Transactional
    fun giveBack(tenant: String, ride: String, trace: String): Returned {
        val now = Instant.now().truncatedTo(ChronoUnit.MILLIS)
        val (event, user, bike) = db.sql("""
            UPDATE ride SET state = 'RETURNED', returned_at = ?,
                   event_id = 'E' || nextval('event')
            WHERE tenant_id = ? AND ride_id = ? AND state = 'RIDING'
            RETURNING event_id, user_id, bike_id""")
            .params(now.atOffset(ZoneOffset.UTC), tenant, ride)
            .query { r, _ -> Triple(r.getString(1), r.getString(2), r.getString(3)) }
            .optional().orElse(null)
            ?: return first(tenant, ride)                    // 이미 반납했어요
        val version = db.sql("""
            UPDATE bike SET state = 'AVAILABLE', ride_id = NULL,
                   version = version + 1
            WHERE tenant_id = ? AND bike_id = ? RETURNING version""")
            .params(tenant, bike).query(Long::class.java).single()
        db.sql("""
            UPDATE ride SET bike_version = ? WHERE tenant_id = ? AND ride_id = ?""")
            .params(version, tenant, ride).update()
        put(RideReturned(event, tenant, ride, user, bike, version, now), trace)
        put(BikeChanged(tenant, bike, version, "AVAILABLE", null), trace)
        return Returned(event, now, version, again = false)
    }
    // #endregion

    private fun already(tenant: String, request: String) = db.sql("""
        SELECT ride_id, rented_version FROM ride WHERE tenant_id = ? AND request_id = ?""")
        .params(tenant, request).query { r, _ -> Rented(r.getString(1), r.getLong(2), again = true) }.optional().orElse(null)
    private fun versionOf(tenant: String, bike: String) =
        db.sql("SELECT version FROM bike WHERE tenant_id = ? AND bike_id = ?").params(tenant, bike).query(Long::class.java).optional().orElse(null)
    private fun first(tenant: String, ride: String) = db.sql("SELECT event_id, returned_at, bike_version FROM ride WHERE tenant_id = ? AND ride_id = ?")
        .params(tenant, ride).query { r, _ -> Returned(r.getString(1), r.getObject(2, OffsetDateTime::class.java).toInstant(), r.getLong(3), again = true) }
        .optional().orElseThrow { NoSuchRide(ride) }

    // #region put
    private fun put(e: RideReturned, trace: String) =
        letter(e.eventId, RETURNS, e.key, Contract.write(e), trace)
    private fun put(b: BikeChanged, trace: String) =
        letter(b.eventId, BIKES, b.key, Contract.write(b), trace)

    private fun letter(id: String, topic: String, key: String, body: String,
                       trace: String) {
        db.sql("""
            INSERT INTO outbox(event_id, topic, record_key, body, trace_id)
            VALUES (?, ?, ?, ?, ?)""").params(id, topic, key, body, trace).update()
    }
    // #endregion
}
