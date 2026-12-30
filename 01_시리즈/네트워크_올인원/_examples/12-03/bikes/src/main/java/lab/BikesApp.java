package lab;

import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 자전거를 빌리고 고치는 작은 API예요. 데이터는 메모리에만 있어서 껐다 켜면 처음으로 돌아가요. */
@SpringBootApplication
@RestController
public class BikesApp {
    record Bike(int id, String place, int battery) {}
    record Rental(int id, int bike) {}
    record NewRental(int bike) {}
    record Change(Integer battery, Integer addBattery) {}
    record Search(String place, int minBattery) {}

    final Map<Integer, Bike> bikes = new ConcurrentSkipListMap<>(Map.of(
            123, new Bike(123, "마포", 80), 124, new Bike(124, "마포", 35), 125, new Bike(125, "성수", 60)));
    final Map<Integer, Rental> rentals = new ConcurrentSkipListMap<>();
    final AtomicInteger next = new AtomicInteger(1);

    public static void main(String[] args) { SpringApplication.run(BikesApp.class, args); }

    // ---- 읽기: 안전 ----
    @GetMapping("/bikes/{id}")
    ResponseEntity<Bike> bike(@PathVariable int id) { return ResponseEntity.of(Optional.ofNullable(bikes.get(id))); }

    @GetMapping("/rentals")
    Collection<Rental> rentals() { return rentals.values(); }

    @RequestMapping(path = "/bikes", method = RequestMethod.QUERY)
    List<Bike> search(@RequestBody Search q) {
        return bikes.values().stream().filter(b -> b.place().equals(q.place()) && b.battery() >= q.minBattery()).toList();
    }

    // ---- 바꾸기: late만큼 답을 늦춰서, 처리는 됐는데 답을 못 받은 상황을 만들어요 ----
    @PostMapping("/rentals")
    ResponseEntity<Rental> rent(@RequestBody NewRental r, @RequestParam(defaultValue = "0") long late) throws InterruptedException {
        Rental made = new Rental(next.getAndIncrement(), r.bike());
        rentals.put(made.id(), made);
        Thread.sleep(late);
        return ResponseEntity.created(URI.create("/rentals/" + made.id())).body(made);
    }

    @PutMapping("/rentals/{id}")                       // 번호를 손님이 정해요: 몇 번을 보내도 하나예요
    ResponseEntity<Rental> put(@PathVariable int id, @RequestBody NewRental r, @RequestParam(defaultValue = "0") long late) throws InterruptedException {
        Rental made = new Rental(id, r.bike());
        boolean created = rentals.put(id, made) == null;
        Thread.sleep(late);
        return created ? ResponseEntity.created(URI.create("/rentals/" + id)).body(made) : ResponseEntity.ok(made);
    }

    @PatchMapping("/bikes/{id}")
    ResponseEntity<Bike> change(@PathVariable int id, @RequestBody Change c) {
        return ResponseEntity.of(Optional.ofNullable(bikes.computeIfPresent(id, (k, b) ->
                new Bike(k, b.place(), c.battery() != null ? c.battery() : b.battery() + c.addBattery()))));
    }

    @DeleteMapping("/rentals/{id}")
    ResponseEntity<Void> delete(@PathVariable int id) {
        return rentals.remove(id) != null ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
