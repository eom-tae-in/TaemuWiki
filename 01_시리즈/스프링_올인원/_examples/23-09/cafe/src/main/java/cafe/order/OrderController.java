package cafe.order;

import cafe.common.CurrentMember;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    public ResponseEntity<OrderView> create(@CurrentMember Long memberId, @Valid @RequestBody OrderRequest request,
                                            UriComponentsBuilder uri) {
        OrderView order = orderService.createOrder(memberId, request.lines().stream()
                .map(l -> new OrderService.Item(l.menuId(), l.quantity())).toList());
        URI location = uri.path("/api/orders/{id}").buildAndExpand(order.id()).toUri();
        return ResponseEntity.created(location).body(order);
    }

    @GetMapping("/{id}")
    public OrderView one(@CurrentMember Long memberId, @PathVariable Long id) {
        return orderService.order(memberId, id);
    }

    @GetMapping
    public OrderPage list(@CurrentMember Long memberId, @RequestParam(defaultValue = "0") @Max(1000) int page,
                          @RequestParam(defaultValue = "20") @Positive @Max(100) int size) {
        var slice = orderService.orders(memberId, PageRequest.of(page, size));
        return new OrderPage(slice.getContent(), slice.hasNext());
    }

    @PostMapping("/{id}/cancel")
    public OrderView cancel(@CurrentMember Long memberId, @PathVariable Long id) {
        return orderService.cancel(memberId, id);
    }

    @GetMapping("/all")
    public OrderPage all(@RequestParam(defaultValue = "0") @Max(1000) int page,
                         @RequestParam(defaultValue = "20") @Positive @Max(100) int size) {
        var slice = orderService.allOrders(PageRequest.of(page, size));
        return new OrderPage(slice.getContent(), slice.hasNext());
    }

    public record OrderRequest(@NotEmpty @Size(max = 20) List<@Valid LineRequest> lines) {
    }

    public record LineRequest(@NotNull Long menuId, @NotNull @Positive @Max(100) Integer quantity) {
    }

    public record OrderPage(List<OrderView> orders, boolean hasNext) {
    }
}
