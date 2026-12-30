package lab;

import java.util.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;
import graphql.execution.instrumentation.Instrumentation;
import graphql.analysis.MaxQueryDepthInstrumentation;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.*;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.graphql.data.method.annotation.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
public class ShopApp {
    public static void main(String[] args) { SpringApplication.run(ShopApp.class, args); }

    @Bean @ConditionalOnExpression("${lab.depth} > 0")
    Instrumentation depth(@Value("${lab.depth}") int max) { return new MaxQueryDepthInstrumentation(max); }
}

record User(long id, String name, String email) { }
record Rental(long id, long bikeId, int minutes) { }
record Bike(long id, String place, int battery) { }

/** 데이터베이스 흉내. 부를 때마다 5ms가 걸리고, 몇 번 불렀는지 세요. */
@Repository
class Db {
    final AtomicInteger asked = new AtomicInteger();
    void ask(String sql) { if (asked.incrementAndGet() <= 8) System.out.println("DB " + sql); try { Thread.sleep(5); } catch (InterruptedException e) { } }
    User user(long id) { ask("user " + id); return new User(id, id == 1 ? "mina" : "user" + id, "u" + id + "@example.com"); }
    List<Rental> rentals(long user, int last) { ask("rentals of " + user); return LongStream.rangeClosed(1, last).mapToObj(i -> new Rental(user * 100 + i, user * 7 + i, (int) i * 10)).toList(); }
    Bike bike(long id) { ask("bike " + id); return make(id); }
    List<Bike> bikes(Collection<Long> ids) { ask("bikes in " + ids); return ids.stream().map(this::make).toList(); }
    List<User> riders(long bike) { ask("riders of " + bike); return LongStream.rangeClosed(1, 3).mapToObj(i -> new User(bike * 3 + i, "user" + (bike * 3 + i), "")).toList(); }
    Bike make(long id) { return new Bike(id, id % 2 == 0 ? "마포" : "강남", (int) (id * 13 % 100)); }
}

/** REST 쪽. 자원마다 주소가 따로예요. */
@RestController
class Rest {
    final Db db; Rest(Db db) { this.db = db; }
    @GetMapping("/users/{id}") User user(@PathVariable long id) { return db.user(id); }
    @GetMapping("/users/{id}/rentals") List<Rental> rentals(@PathVariable long id, @RequestParam(defaultValue = "5") int last) { return db.rentals(id, last); }
    @GetMapping("/bikes/{id}") Bike bike(@PathVariable long id) { return db.bike(id); }
    @GetMapping("/asked") int asked() { return db.asked.getAndSet(0); }            // 지금까지 데이터베이스를 부른 수
}

/** GraphQL 쪽. 필드마다 값을 찾아 주는 함수를 붙여요. */
@Controller
class Graph {
    final Db db; Graph(Db db) { this.db = db; }
    @QueryMapping User user(@Argument long id) { return db.user(id); }
    @QueryMapping Bike bike(@Argument long id) { if (id > 200) throw new IllegalArgumentException("없는 자전거"); return db.bike(id); }
    @SchemaMapping List<Rental> rentals(User user, @Argument int last) { return db.rentals(user.id(), last); }
    @SchemaMapping List<User> riders(Bike bike) { return db.riders(bike.id()); }
}

@Controller @ConditionalOnProperty(name = "lab.batch", havingValue = "false")
class OneByOne {
    final Db db; OneByOne(Db db) { this.db = db; }
    @SchemaMapping Bike bike(Rental rental) { return db.bike(rental.bikeId()); }                 // 대여마다 한 번씩 불려요
}

@Controller @ConditionalOnProperty(name = "lab.batch", havingValue = "true")
class Together {
    final Db db; Together(Db db) { this.db = db; }
    @BatchMapping Map<Rental, Bike> bike(List<Rental> rentals) {                                 // 대여를 모아 한 번만 불려요
        var found = db.bikes(rentals.stream().map(Rental::bikeId).distinct().toList()).stream().collect(Collectors.toMap(Bike::id, b -> b));
        return rentals.stream().collect(Collectors.toMap(r -> r, r -> found.get(r.bikeId())));
    }
}
