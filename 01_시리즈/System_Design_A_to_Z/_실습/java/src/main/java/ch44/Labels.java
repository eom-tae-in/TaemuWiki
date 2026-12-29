package ch44;

import static lab.Lab.*;
import io.micrometer.core.instrument.*;
import io.micrometer.prometheusmetrics.*;
import java.time.Duration;

/** 지표에 라벨을 하나 더 붙이면 시계열이 몇 개로 늘까요? */
public class Labels {
    static final String[] ROUTES = {"/v1/ride-intents", "/v1/ride-intents/{id}", "/v1/rides/{id}/return", "/v1/stations/nearby"};
    static final String[] STATUS = {"200", "202", "404", "409", "503"};
    // #region record
    static void record(MeterRegistry to, int request, boolean withRide) {
        var tags = Tags.of("uri", ROUTES[request % 4], "status", STATUS[request % 5], "tenant", request % 2 == 0 ? "A" : "B");
        if (withRide) tags = tags.and("ride", "R" + request);          // 요청마다 다른 값
        Timer.builder("http.server.requests").tags(tags)
            .serviceLevelObjectives(Duration.ofMillis(100), Duration.ofMillis(300), Duration.ofSeconds(1))
            .register(to).record(Duration.ofMillis(request % 400));
    }
    // #endregion
    public static void main(String[] a) {
        say("붙인 라벨                 요청       시계열   한 번 긁을 때   앱 메모리");
        for (boolean ride : new boolean[] {false, true}) {
            var to = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT); long before = used();
            for (int i = 0; i < 100_000; i++) record(to, i, ride);
            long after = used(); String page = to.scrape();
            long series = page.lines().filter(l -> !l.startsWith("#")).count();
            say("%s%,8d  %,10d  %,9.0fKB  %10s", pad(ride ? "경로·상태·지역·대여 번호" : "경로·상태·지역", 26), 100_000, series, page.length() / 1000.0, after - before < 1e6 ? "1MB 미만" : "%.0fMB".formatted((after - before) / 1e6));
            to.close();
        }
    }
    static long used() { for (int i = 0; i < 3; i++) System.gc(); var r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }
}
