package ch29;

import boot.Boot;
import ch28.BikeView;
import lab.Lab;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cache.annotation.*;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

import static lab.Lab.*;

/** 아무 설정 없이 쓰면 키, 유효기간, 없는 값이 어떻게 되나요? */
@SpringBootConfiguration
@EnableAutoConfiguration
@EnableCaching
@Import(DefaultTraps.Plain.class)
public class DefaultTraps {
    static final AtomicInteger DB = new AtomicInteger();

    @Component
    public static class Plain {
        @Cacheable("bikes")  public BikeView bike(String tenant, String id) { DB.incrementAndGet(); return id.equals("B99") ? null : new BikeView(8, "HELD"); }
        // #region names
        @Cacheable("names")
        public String bikeName(String id)    { return "자전거 " + id; }
        @Cacheable("names")                              // 같은 캐시 이름, 같은 인자
        public String stationName(String id) { return "대여소 " + id; }
        // #endregion
        @Cacheable(cacheNames = "some", unless = "#result == null") public String found(String id) { DB.incrementAndGet(); return id.equals("B99") ? null : id; }
        @Cacheable(cacheNames = "some", condition = "#id.length() > 2") public String longOnly(String id) { DB.incrementAndGet(); return id; }
    }
    static int calls(Runnable work) { DB.set(0); work.run(); return DB.get(); }

    public static void main(String[] args) {
        try (var lab = Lab.redis(); var app = Boot.start(lab.port, null, DefaultTraps.class)) {
            var p = app.getBean(Plain.class);
            p.bike("A", "B17"); pause(200);
            say("키 %s, 남은 시간 %s", lab.cli("KEYS", "*"), lab.cli("TTL", "bikes::SimpleKey [A, B17]"));
            String first = p.bikeName("17"); pause(100);
            say("17번 자전거의 이름은 %s, 17번 대여소의 이름도 %s", first, p.stationName("17"));
            say("없는 자전거를 두 번: 원본 %d번, 저장된 값 %s바이트", calls(() -> { p.bike("A", "B99"); pause(100); p.bike("A", "B99"); }), lab.cli("STRLEN", "bikes::SimpleKey [A, B99]"));
            say("unless로 null을 안 담으면: 원본 %d번", calls(() -> { p.found("B99"); pause(100); p.found("B99"); }));
            say("condition이 거짓이면: 원본 %d번", calls(() -> { p.longOnly("17"); pause(100); p.longOnly("17"); }));
        }
    }
}
