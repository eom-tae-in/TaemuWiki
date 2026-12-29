package modutta.ops;

import java.util.*;
import java.util.stream.Collectors;
import modutta.shared.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.*;

/** 운영자가 쓰는 주소. 지역은 주소에 적고, 볼 수 있는지는 Regions가 정해요. */
@RestController
@RequestMapping("/v1/ops/{region}")
class OpsController {
    private final JdbcClient db; private final Regions regions;
    OpsController(JdbcClient db, Regions regions) { this.db = db; this.regions = regions; }

    record Line(long id, String bikeId, String state) {}
    record Page(List<Line> rides, long total, String next) {}

    // #region search
    @GetMapping("/rides")
    Page search(Caller who, @PathVariable String region, @RequestParam String state,
                @RequestParam(defaultValue = "R0") String after) {
        String here = regions.open(who, region, "SEARCH");
        long from = number(after);                            // 고쳐 보내도 이 지역 안에서만 움직여요
        var found = db.sql("""
            SELECT id, bike_id, state FROM rides
             WHERE tenant_id = ? AND state = ? AND id > ? ORDER BY id LIMIT 20""")
            .params(here, state, from).query(Line.class).list();
        long total = db.sql("SELECT count(*) FROM rides WHERE tenant_id = ? AND state = ?")
            .params(here, state).query(Long.class).single();  // 개수에도 지역 조건이 있어야 해요
        regions.write(who, here, "SEARCH", true, found.size());
        return new Page(found, total, found.size() < 20 ? null : "R" + found.getLast().id());
    }
    // #endregion

    private static long number(String ride) {
        if (!ride.matches("R\\d{1,18}")) throw new Problem(HttpStatus.BAD_REQUEST, "bad-cursor", "처음부터 다시 찾아 주세요", "FIX_REQUEST");
        return Long.parseLong(ride.substring(1));
    }

    // #region export
    @GetMapping(value = "/rides/export", produces = "text/csv;charset=UTF-8")
    String export(Caller who, @PathVariable String region) {
        String here = regions.open(who, region, "EXPORT");
        var rows = db.sql("""
            SELECT 'R' || id || ',' || bike_id || ',' || state || ',' || created_at::date
              FROM rides WHERE tenant_id = ? ORDER BY id LIMIT 1000""")   // 누가 탔는지는 빼요
            .param(here).query(String.class).list();
        regions.write(who, here, "EXPORT", true, rows.size());
        return "ride,bike,state,day\n" + rows.stream().collect(Collectors.joining("\n"));
    }
    // #endregion

    @PostMapping("/bikes/{bike}/out-of-service")
    ResponseEntity<Void> takeOut(Caller who, @PathVariable String region, @PathVariable String bike) {
        String here = regions.open(who, region, "TAKE_OUT");
        int n = db.sql("UPDATE bikes SET in_service = false WHERE tenant_id = ? AND bike_id = ?").params(here, bike).update();
        regions.write(who, here, "TAKE_OUT", true, n);
        if (n == 0) throw new Problem(HttpStatus.NOT_FOUND, "bike-not-found", "이 지역에 없는 자전거예요", "CHECK_BIKE_NUMBER");
        return ResponseEntity.noContent().build();
    }
}
