package modutta.map

import java.time.Duration
import java.time.Instant
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import modutta.shared.Caller
import modutta.shared.Problem
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@ConditionalOnProperty("modutta.map.enabled")
class MapController(private val tiles: TileStore) {
    data class Item(val stationId: String, val name: String, val distanceM: Int, val bikes: Int, val observedAt: Instant)
    /** stale이면 옛 숫자, partial이면 확인 못 한 칸이 있다는 뜻이에요. */
    data class Answer(val items: List<Item>, val stale: Boolean, val partial: Boolean, val observedAt: Instant)

    // #region nearby
    @GetMapping("/v1/stations/nearby")
    fun nearby(who: Caller, @RequestParam lon: Double, @RequestParam lat: Double,
               @RequestParam(defaultValue = "500") radius: Int): ResponseEntity<Answer> {
        if (lon !in 124.0..132.0 || lat !in 33.0..39.0 || radius !in 50..2000)
            throw Problem(HttpStatus.BAD_REQUEST, "bad-place",
                "좌표를 확인해 주세요. 경도(lon)는 127쯤, 위도(lat)는 37쯤이에요", "FIX_REQUEST")
        val asked = around(lon, lat, radius).map { (x, y) -> tiles.tile(who.tenant, x, y) }
        val known = asked.filterNotNull()
        if (known.isEmpty()) throw Problem(HttpStatus.SERVICE_UNAVAILABLE,
            "map-unknown", "지금은 자전거 수를 확인할 수 없어요", "TRY_LATER")
        val items = known.flatMap { t -> t.stations.map { s -> Item(s.stationId, s.name,
                    meters(lon, lat, s.lon, s.lat).roundToInt(), s.bikes, t.observedAt) } }
            .filter { it.distanceM <= radius }
            .sortedWith(compareBy({ it.distanceM }, { it.stationId }))
        val answer = Answer(items, stale = known.any { !tiles.fresh(it) },
            partial = known.size < asked.size, observedAt = known.minOf { it.observedAt })
        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(Duration.ofSeconds(5)).cachePrivate()).body(answer)
    }
    // #endregion

    // #region around
    /** 반지름을 다 덮는 칸들. 경도 1도는 위도가 높을수록 짧아요. */
    private fun around(lon: Double, lat: Double, radius: Int): List<Pair<Int, Int>> {
        val dLat = radius / 111_000.0
        val dLon = radius / (111_000.0 * cos(Math.toRadians(lat)))
        fun cells(at: Double, d: Double) =
            floor((at - d) * 100).toInt()..<ceil((at + d) * 100).toInt()
        return cells(lon, dLon).flatMap { x -> cells(lat, dLat).map { y -> x to y } }
    }
    // #endregion
    private fun meters(lon1: Double, lat1: Double, lon2: Double, lat2: Double): Double {
        val a = Math.toRadians(lat1); val b = Math.toRadians(lat2)
        val h = sin((b - a) / 2).pow(2) + cos(a) * cos(b) * sin(Math.toRadians(lon2 - lon1) / 2).pow(2)
        return 2 * 6_371_000 * asin(sqrt(min(1.0, h)))
    }
}
