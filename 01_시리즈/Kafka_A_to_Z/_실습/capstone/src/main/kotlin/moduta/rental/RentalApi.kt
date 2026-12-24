package moduta.rental

import java.util.UUID
import org.springframework.context.annotation.Profile
import org.springframework.http.*
import org.springframework.web.bind.annotation.*

@RestController
@Profile("rental")
class RentalApi(private val rentals: Rentals) {
    // #region api
    @PostMapping("/rides")
    fun rent(@RequestBody r: Rent, @RequestHeader("Idempotency-Key") request: String,
             @RequestHeader("X-Trace-Id") trace: String?) =
        rentals.rent(r, request, trace ?: UUID.randomUUID().toString())

    @PostMapping("/rides/{tenant}/{ride}/return")
    fun giveBack(@PathVariable tenant: String, @PathVariable ride: String,
                 @RequestHeader("X-Trace-Id") trace: String?) =
        rentals.giveBack(tenant, ride, trace ?: UUID.randomUUID().toString())

    @ExceptionHandler fun gone(e: BikeGone) = ResponseEntity.status(HttpStatus.CONFLICT)
        .body(mapOf("message" to e.message, "version" to e.now))
    // #endregion
    @ExceptionHandler fun none(e: NoSuchRide) = ResponseEntity.status(HttpStatus.NOT_FOUND).body(mapOf("message" to e.message))
}
