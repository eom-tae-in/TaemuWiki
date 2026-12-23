package cafe.menu;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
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
@RequestMapping("/api/menus")
public class MenuController {
    private final MenuService menuService;

    public MenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping
    public List<MenuResponse> list() {
        return menuService.menus().stream().map(MenuResponse::from).toList();
    }

    @GetMapping("/{id}")
    public MenuResponse one(@PathVariable Long id) {
        return MenuResponse.from(menuService.menu(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<MenuResponse> register(@Valid @RequestBody MenuRequest request, UriComponentsBuilder uri) {
        Menu menu = menuService.register(request.name(), request.price(), request.stock());
        URI location = uri.path("/api/menus/{id}").buildAndExpand(menu.id()).toUri();
        return ResponseEntity.created(location).body(MenuResponse.from(menu));
    }

    public record MenuRequest(@NotBlank @Size(max = 30) String name, @NotNull @Positive @Max(1_000_000) Integer price,
                              @NotNull @PositiveOrZero Integer stock) {
    }

    public record MenuResponse(Long id, String name, int price) {
        static MenuResponse from(Menu menu) {
            return new MenuResponse(menu.id(), menu.name(), menu.price());
        }
    }
}
