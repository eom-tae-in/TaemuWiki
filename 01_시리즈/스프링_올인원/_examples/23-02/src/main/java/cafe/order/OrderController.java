package cafe.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request, UriComponentsBuilder uri) {
        Order order = orderService.createOrder(request.memberName(), request.menuName());
        URI location = uri.path("/api/orders/{id}").buildAndExpand(order.id()).toUri();
        return ResponseEntity.created(location).body(OrderResponse.from(order));
    }

    @GetMapping("/{id}")
    public OrderResponse one(@PathVariable Long id) {
        return OrderResponse.from(orderService.order(id));
    }

    public record OrderRequest(@NotBlank String memberName, @NotBlank String menuName) {
    }

    public record OrderResponse(Long id, String memberName, String menuName, int price, int discount, int finalPrice) {
        static OrderResponse from(Order order) {
            return new OrderResponse(order.id(), order.memberName(), order.menuName(),
                    order.price(), order.discount(), order.finalPrice());
        }
    }
}
