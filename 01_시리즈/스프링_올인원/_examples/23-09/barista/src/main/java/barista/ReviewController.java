package barista;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
class ReviewController {
    private final Reviews reviews;
    private final CafeApi cafe;

    ReviewController(Reviews reviews, CafeApi cafe) {
        this.reviews = reviews;
        this.cafe = cafe;
    }

    /** 마셔 본 사람만 써요. */
    @PostMapping("/api/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    void write(@AuthenticationPrincipal Jwt login, @Valid @RequestBody ReviewRequest request) {
        boolean bought = cafe.recentOrders(login.getTokenValue(), 100).stream()
                .filter(order -> order.status().equals("PAID") || order.status().equals("COMPLETED"))
                .flatMap(order -> order.lines().stream()).anyMatch(line -> line.menuName().equals(request.menu()));
        if (!bought) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "마셔 본 메뉴에만 후기를 쓸 수 있어요");
        }
        reviews.write(Long.parseLong(login.getSubject()), request.menu(), request.text());
    }

    record ReviewRequest(@NotBlank String menu, @NotBlank @Size(max = 300) String text) {
    }
}
