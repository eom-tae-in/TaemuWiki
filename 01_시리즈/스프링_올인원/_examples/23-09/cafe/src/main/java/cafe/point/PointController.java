package cafe.point;

import cafe.common.CurrentMember;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/points")
public class PointController {
    private final PointService points;

    public PointController(PointService points) {
        this.points = points;
    }

    @GetMapping
    public Balance balance(@CurrentMember Long memberId) {
        return new Balance(points.balance(memberId));
    }

    public record Balance(int points) {
    }
}
