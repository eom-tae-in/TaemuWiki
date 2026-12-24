package bike.web;

import bike.map.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 지도. 위치는 앱이 오래 들고 있고, 움직일 때마다 묻는 것은 수량뿐이에요. */
@RestController
@RequestMapping("/{tenant}/map")
public class MapController {
    private final MapView map; private final Wide wide;
    public MapController(MapView map, Wide wide) { this.map = map; this.wide = wide; }

    @GetMapping("/places") public Map<String, List<Place>> places(@PathVariable String tenant, @RequestParam List<String> tiles) { return map.places(tenant, tiles); }
    @GetMapping("/counts") public Map<String, Counts> counts(@PathVariable String tenant, @RequestParam List<String> tiles) { return map.counts(tenant, tiles); }
    @GetMapping("/wide")   public Wide.Sums wide(@PathVariable String tenant) { return wide.sums(tenant); }

    @ExceptionHandler(MapView.TooWide.class)
    ResponseEntity<Map<String, String>> tooWide(MapView.TooWide e) { return ResponseEntity.badRequest().body(Map.of("why", "TOO_WIDE", "use", "/map/wide")); }
}
