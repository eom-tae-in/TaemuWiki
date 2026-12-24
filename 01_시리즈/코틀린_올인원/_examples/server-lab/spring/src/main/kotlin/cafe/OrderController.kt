package cafe

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

// region dto
data class NewOrder(
    @NotBlank val menu: String,
    @Positive val cups: Int = 1,
)

data class OrderView(val id: Long, val menu: String, val cups: Int)

fun Order.toView() = OrderView(checkNotNull(id), menu, cups)
// endregion

// region controller
@RestController
@RequestMapping("/orders")
class OrderController(private val orders: OrderService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun place(@Valid @RequestBody order: NewOrder): OrderView =
        orders.place(order.menu, order.cups).toView()

    @GetMapping("/{id}")
    fun find(@PathVariable id: Long): OrderView =
        orders.find(id)?.toView()
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND)
}
// endregion

// region greeting
@RestController
@RequestMapping(produces = ["text/plain;charset=UTF-8"])
class GreetingController(private val cafe: CafeProperties) {
    @GetMapping("/hello")
    fun hello(@RequestParam guest: String?): String =
        "${cafe.name}입니다, ${guest ?: "손님"}"

    @GetMapping("/call")
    fun call(@RequestParam guest: String): String = "$guest 님, 나왔어요"
}
// endregion
