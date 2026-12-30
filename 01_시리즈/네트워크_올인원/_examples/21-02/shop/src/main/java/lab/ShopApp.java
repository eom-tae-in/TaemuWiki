package lab;

import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 같은 자전거 가게를 두 가지로 열어요. /api 하나로 모두 하는 문(터널)과, 자원마다 주소가 있는 문(REST)이에요. */
@SpringBootApplication
public class ShopApp {
    public static void main(String[] args) { SpringApplication.run(ShopApp.class, args); }
}

record Bike(long id, String place, int battery) { }
record Rental(long id, long bikeId, String state) { }
record NewRental(long bikeId) { }
record Change(String state) { }

@RestController
class Shop {
    final Map<Long, Bike> bikes = new ConcurrentSkipListMap<>();
    final Map<Long, Rental> rentals = new ConcurrentSkipListMap<>();
    final AtomicLong number = new AtomicLong();

    Shop() { for (long i = 1; i <= 9; i++) bikes.put(i, new Bike(i, i <= 5 ? "마포" : "강남", 100 - (int) i * 10)); }

    // ---- 자원마다 주소가 있는 문 ----
    @GetMapping("/bikes/{id}")
    ResponseEntity<Bike> bike(@PathVariable long id) {
        System.out.println("앱까지 옴: GET /bikes/" + id);
        Bike b = bikes.get(id);
        if (b == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "자전거 " + id + "번은 없어요");
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(5, TimeUnit.SECONDS).cachePublic()).body(b);
    }

    @PostMapping("/rentals")                                       // 빌리기 = "대여"라는 자원을 하나 만들기
    ResponseEntity<Map<String, Object>> rent(@RequestBody NewRental ask) {
        if (!bikes.containsKey(ask.bikeId())) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "없는 자전거예요");
        synchronized (rentals) {
            if (rentals.values().stream().anyMatch(r -> r.bikeId() == ask.bikeId() && r.state().equals("riding")))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 누가 타고 있어요");
            var r = new Rental(number.incrementAndGet(), ask.bikeId(), "riding");
            rentals.put(r.id(), r);
            return ResponseEntity.created(URI.create("/rentals/" + r.id())).body(view(r));
        }
    }

    @GetMapping("/rentals/{id}") Map<String, Object> rental(@PathVariable long id) { return view(find(id)); }

    @PatchMapping("/rentals/{id}")                                 // 반납하기 = 상태를 바꾸기. 두 번 불러도 결과가 같아요
    Map<String, Object> change(@PathVariable long id, @RequestBody Change c) {
        if (!"returned".equals(c.state())) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "returned만 돼요");
        find(id);
        return view(rentals.computeIfPresent(id, (k, r) -> new Rental(r.id(), r.bikeId(), "returned")));
    }

    Rental find(long id) { var r = rentals.get(id); if (r == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "대여 " + id + "번은 없어요"); return r; }

    static Map<String, Object> view(Rental r) {                    // 지금 할 수 있는 일만 링크로 알려 줘요
        var links = new LinkedHashMap<String, String>();
        links.put("self", "/rentals/" + r.id()); links.put("bike", "/bikes/" + r.bikeId());
        if (r.state().equals("riding")) links.put("return", "/rentals/" + r.id());
        var v = new LinkedHashMap<String, Object>();
        v.put("id", r.id()); v.put("state", r.state()); v.put("links", links); return v;
    }

    // ---- 문 하나로 모두 하는 쪽 ----
    @PostMapping("/api")
    Map<String, Object> api(@RequestBody Map<String, Object> ask) {
        System.out.println("앱까지 옴: POST /api " + ask);
        Bike b = bikes.get(((Number) ask.get("id")).longValue());
        return b == null ? Map.of("ok", false, "error", "없는 자전거") : Map.of("ok", true, "bike", b);
    }

    // ---- "다음 쪽"을 서버가 기억하는 쪽과 손님이 들고 다니는 쪽 ----
    final Map<String, Integer> where = new ConcurrentHashMap<>();
    @GetMapping("/next") List<Long> next(@RequestParam String user) {
        int from = where.merge(user, 3, Integer::sum) - 3;
        return bikes.keySet().stream().skip(from).limit(3).toList();
    }
    @GetMapping("/bikes") List<Long> after(@RequestParam(defaultValue = "0") long after) {
        return bikes.keySet().stream().filter(i -> i > after).limit(3).toList();
    }
}
