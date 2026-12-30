package lab;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/** 자전거 하나를 보여 주고 고쳐요. 304를 만드는 두 방법의 차이와, 동시에 고칠 때를 봐요. */
@SpringBootApplication
@RestController
public class App {
    record Bike(long id, String name, long version) { }
    final ConcurrentHashMap<Long, Bike> db = new ConcurrentHashMap<>();

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
    App() { db.put(123L, new Bike(123, "빨간 자전거", 1)); }

    /** 답을 다 만든 뒤 지문을 떠요. /filter로 시작하는 주소에만 걸어요. */
    @Bean FilterRegistrationBean<ShallowEtagHeaderFilter> etag() {
        var f = new FilterRegistrationBean<>(new ShallowEtagHeaderFilter()); f.addUrlPatterns("/filter/*"); return f;
    }

    @GetMapping("/filter/bikes/{id}") Bike filter(@PathVariable long id) { return heavy(db.get(id)); }

    /** 버전 번호만 먼저 보고, 같으면 무거운 일을 건너뛰어요. */
    @GetMapping("/bikes/{id}") ResponseEntity<Bike> bike(@PathVariable long id, WebRequest request) {
        long version = db.get(id).version();
        if (request.checkNotModified("\"" + version + "\"")) return null;          // 304를 보내고 끝나요
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(heavy(db.get(id)));   // ETag는 위에서 이미 붙였어요
    }

    /** 내가 본 버전일 때만 고쳐요. 그사이 남이 고쳤으면 412예요. */
    @PutMapping("/bikes/{id}") ResponseEntity<String> rename(@PathVariable long id, @RequestParam String name,
            @RequestHeader(name = "If-Match", required = false) String seen) {
        if (seen == null) return ResponseEntity.status(428).body("If-Match가 필요해요");
        boolean[] ok = { false };
        Bike now = db.computeIfPresent(id, (k, b) -> { ok[0] = seen.equals("\"" + b.version() + "\""); return ok[0] ? new Bike(k, name, b.version() + 1) : b; });
        return ResponseEntity.status(ok[0] ? 200 : 412).eTag("\"" + now.version() + "\"").body(ok[0] ? "고쳤어요" : "그사이 바뀌었어요");
    }

    static Bike heavy(Bike b) { try { Thread.sleep(Duration.ofMillis(200)); } catch (InterruptedException e) { } return b; }   // 여러 표를 합치는 흉내
}
