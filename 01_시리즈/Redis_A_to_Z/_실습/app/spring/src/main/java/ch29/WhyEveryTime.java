package ch29;

import boot.Boot;
import ch28.BikeView;
import lab.Lab;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.*;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** @Cacheable을 붙였는데 원본을 몇 번 부르나요? 부르는 자리만 바꿔 봐요. */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({CacheConfig.class, WhyEveryTime.BikeQuery.class, WhyEveryTime.StationQuery.class})
public class WhyEveryTime {
    static final AtomicInteger DB = new AtomicInteger();

    // #region self
    @Component
    public static class BikeQuery {
        @Cacheable(cacheNames = "bikes", key = "'{' + #tenant + ':' + #bike + '}'")
        public BikeView find(String tenant, String bike) {
            DB.incrementAndGet();                       // 원본을 부른 횟수
            return new BikeView(8, "HELD");
        }
        public List<BikeView> findAll(String tenant, List<String> bikes) {
            return bikes.stream().map(b -> find(tenant, b)).toList();   // this.find
        }
    }
    // #endregion
    // #region apart
    @Component
    public static class StationQuery {
        final BikeQuery bikes;                          // 스프링이 넣어 준 것
        StationQuery(BikeQuery bikes) { this.bikes = bikes; }
        public List<BikeView> findAll(String tenant, List<String> ids) {
            return ids.stream().map(b -> bikes.find(tenant, b)).toList();
        }
    }
    // #endregion
    static int calls(Runnable work) { DB.set(0); work.run(); return DB.get(); }

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var app = Boot.start(lab.port, null, WhyEveryTime.class)) {
            var q = app.getBean(BikeQuery.class); var s = app.getBean(StationQuery.class); var three = List.of("B17", "B17", "B17");
            say("고른 CacheManager: %s", app.getBean(CacheManager.class).getClass().getSimpleName());
            say("주입받은 BikeQuery의 진짜 종류: %s", q.getClass().getSimpleName().replaceAll("\\$\\$.*", "\\$\\$..."));
            say("같은 객체 안에서 세 번:  원본 %d번, Redis의 키 %s", calls(() -> q.findAll("A", three)), lab.cli("KEYS", "*").isEmpty() ? "없음" : "있음");
            say("밖에서 세 번:            원본 %d번, Redis의 키 %s", calls(() -> { for (var b : three) q.find("A", b); }), lab.cli("KEYS", "*"));
            say("다른 빈을 거쳐 세 번:    원본 %d번", calls(() -> s.findAll("A", three)));
            say("값 %s, 남은 시간 %s초", lab.cli("GET", "lab05:v2:bikes::{A:B17}"), lab.cli("TTL", "lab05:v2:bikes::{A:B17}"));
        }
    }
}
