package ride.map;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import ride.rental.BikesAtStation;
import ride.rental.BikesAtStation.Free;

/** 지도의 사본. 0.3초마다 새로 읽고, 언제 본 것인지 함께 말해요. */
@RestController
class StationMap {
    record Shown(String station, List<String> bikes, long version, Instant observedAt, String note) { }
    private record Copy(List<Free> free, long version, Instant at) { }

    private final BikesAtStation rental; private final InstantSource clock;
    private volatile Copy copy = new Copy(List.of(), 0, Instant.EPOCH);
    StationMap(BikesAtStation rental, InstantSource clock) { this.rental = rental; this.clock = clock; }

    @Scheduled(fixedDelay = 300) public void refresh() {
        var now = rental.all();
        copy = new Copy(now, now.equals(copy.free) ? copy.version : copy.version + 1, clock.instant());
    }
    @GetMapping("/tenants/{t}/stations/{s}") Shown show(@PathVariable String t, @PathVariable String s) {
        var c = copy;
        return new Shown(s, c.free.stream().filter(f -> f.tenant().equals(t) && f.station().equals(s)).map(Free::bike).collect(Collectors.toList()), c.version, c.at, "보인다고 빌린 것은 아니에요. 요청이 받아들여져야 내 것이에요");
    }
}
