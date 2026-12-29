package modutta.map

import com.zaxxer.hikari.HikariDataSource
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import org.springframework.beans.factory.DisposableBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component

@ConfigurationProperties("modutta.map")
data class MapSettings(val enabled: Boolean, val cached: Boolean, val dbUrl: String, val freshFor: Duration, val keepFor: Duration)

data class Station(val stationId: String, val name: String, val lon: Double, val lat: Double, val bikes: Int)

/** 지도 한 칸. 대여소가 하나도 없는 칸도 "비어 있음을 확인했다"는 답이에요. */
data class Tile(val observedAt: Instant, val stations: List<Station>)

/** 지도의 원본 조회예요. 연결 네 개짜리 제 풀을 따로 써서, 지도가 느려도 대여의 연결은 남아 있어요. */
@Component
@ConditionalOnProperty("modutta.map.enabled")
class StationSource(set: MapSettings) : DisposableBean {
    private val pool = HikariDataSource().apply {
        jdbcUrl = set.dbUrl; username = "map_reader"; maximumPoolSize = 4; connectionTimeout = 300
        connectionInitSql = "SET statement_timeout = '500ms'"; poolName = "map"; initializationFailTimeout = -1
    }
    private val db = JdbcClient.create(pool)

    // #region read
    /** 한 칸은 가로세로 0.01도예요. x = 12700, y = 3750이면 경도 127.00~127.01, 위도 37.50~37.51 */
    fun read(tenant: String, x: Int, y: Int): Tile {
        val at = db.sql("SELECT now()").query(OffsetDateTime::class.java).single()
        val found = db.sql("""
            SELECT s.station_id, s.name, s.lon, s.lat,
                   count(b.bike_id) FILTER (WHERE b.held_by IS NULL AND b.in_service) AS bikes
              FROM stations s LEFT JOIN bikes b USING (tenant_id, station_id)
             WHERE s.tenant_id = ? AND s.lon >= ? AND s.lon < ? AND s.lat >= ? AND s.lat < ?
             GROUP BY s.station_id, s.name, s.lon, s.lat""")
            .params(tenant, x / 100.0, (x + 1) / 100.0, y / 100.0, (y + 1) / 100.0)
            .query { r, _ -> Station(r.getString(1), r.getString(2),
                                     r.getDouble(3), r.getDouble(4), r.getInt(5)) }.list()
        return Tile(at.toInstant(), found)
    }
    // #endregion
    override fun destroy() = pool.close()
}
