package ch47;

import bike.map.*;
import ch44.City;

import java.util.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 잘 돌던 중에 Redis가 사라져요. 두 설계가 화면에 무엇을 보여 주나요? 빈칸은 "확인 중"으로 그리는 조각이에요. */
public class WhenItDies {
    public static void main(String[] args) throws Exception {
        for (String near : new String[]{"0", "1s"})
            try (var city = new City("rd47d", 10, MapView.GRID)) {
                var app = city.server("bike.map.near=" + near); var map = app.getBean(MapView.class); var db = app.getBean(Stations.class);
                say(near.equals("0") ? "Redis 하나" : "서버 안과 Redis");
                for (String when : new String[]{"", "평소", "Redis가 죽음"}) {
                    if (when.startsWith("Redis")) { sh("docker", "kill", city.lab.container); pause(200); }
                    var holes = new AtomicInteger(); var tiles = new AtomicInteger(); var age = new AtomicLong(); db.asked().reset();
                    double[] took = WhereItBreaks.run(city, t -> { var got = map.counts("A", t); tiles.addAndGet(t.size()); holes.addAndGet(t.size() - got.size()); got.values().forEach(c -> age.accumulateAndGet(c.age(), Math::max)); return got; }, 1600, null);
                    if (when.isEmpty()) continue;                                                        // 몸풀기
                    say("  %s p99 %5.1fms  빈칸 %4.1f%%  가장 오래된 값 %.1f초  원본 1초에 %,3.0f번", pad(when, 13), WhereItBreaks.at(took, .99), 100.0 * holes.get() / tiles.get(), age.get() / 1000.0, db.asked().sum() / (double) WhereItBreaks.SECONDS);
                }
            }
    }
}
