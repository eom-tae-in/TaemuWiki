package bike.web;

import bike.ride.*;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.*;
import java.util.Map;

/** 반납 통지를 받고, 대여 한 건을 보여줘요. */
@RestController @Profile("ride") @RequestMapping("/tenants/{tenant}")
public class RideController {
    public record Notice(String rideId, OffsetDateTime returnedAt) {}
    public record View(String rideId, String bikeId, boolean returned, int won) {}

    private final ReturnDesk returns;
    private final RideBook book;
    private final FeeLedger ledger;
    public RideController(ReturnDesk returns, RideBook book, FeeLedger ledger) { this.returns = returns; this.book = book; this.ledger = ledger; }

    @PostMapping("/returns") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void back(@PathVariable String tenant, @RequestBody Notice n) { returns.giveBack(tenant, n.rideId(), n.returnedAt().toEpochSecond()); }

    /** 자기 대여만 볼 수 있어요. 남의 대여는 없는 것처럼 답해요. */
    @GetMapping("/rides/{ride}")
    public ResponseEntity<View> one(@PathVariable String tenant, @PathVariable String ride, Principal who) {
        return ResponseEntity.of(book.find(tenant, ride).filter(r -> r.riderId().equals(who.getName()))
                .map(r -> new View(r.rideId(), r.bikeId(), r.returnedAt() != null, ledger.won(tenant, ride))));
    }
    @ExceptionHandler(ReturnDesk.DifferentTime.class) @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict() { return Map.of("code", "RETURN_TIME_DIFFERS"); }
    @ExceptionHandler(ReturnDesk.NoRide.class) @ResponseStatus(HttpStatus.NOT_FOUND)
    Map<String, String> none() { return Map.of("code", "RIDE_NOT_FOUND"); }
}
