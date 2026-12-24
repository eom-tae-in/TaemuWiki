package ch47;

import bike.map.*;
import ch44.City;
import lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 같은 지도를 네 가지 설계로 보여 줘요. 손님을 네 배씩 늘리면 어디에서 목표(p99 50ms)를 넘나요? */
public class WhereItBreaks {
    static final int SECONDS = 3; static final Grid GRID = MapView.GRID;
    interface Shape { Map<String, Counts> show(List<String> tiles); }

    public static void main(String[] args) throws Exception {
        try (var city = new City("rd47", 10, GRID)) {
            var one = city.server("bike.map.near=0"); var two = city.server();           // Redis만, 서버 안까지
            var direct = city.server().getBean(Stations.class); var redis = one.getBean(MapView.class); var both = two.getBean(MapView.class);
            for (int i = 0; i < 3; i++) for (Shape s : List.<Shape>of(t -> direct.counts("A", t), t -> redis.counts("A", t), t -> both.counts("A", t))) run(city, s, 300, null);   // 몸풀기
            int[] loads = {100, 400, 800, 1600};
            city.db.run("ALTER TABLE station DROP INDEX by_tile;\nALTER TABLE bike_place DROP INDEX by_station");
            row("원본만, 색인 없음", city, t -> direct.counts("A", t), direct, new int[]{25});
            city.db.run("ALTER TABLE station ADD INDEX by_tile (tenant_id, tile_id);\nALTER TABLE bike_place ADD INDEX by_station (tenant_id, station_id);\nANALYZE TABLE station, bike_place");
            row("원본만, 색인 있음", city, t -> direct.counts("A", t), direct, loads);
            row("Redis 하나", city, t -> redis.counts("A", t), one.getBean(Stations.class), loads);
            row("서버 안과 Redis", city, t -> both.counts("A", t), two.getBean(Stations.class), loads);
        }
    }
    static void row(String name, City city, Shape s, Stations db, int[] loads) throws Exception {
        say("%s", name);
        for (int load : loads) {
            db.asked().reset(); double[] took = run(city, s, load, null); long slow = Arrays.stream(took).filter(t -> t > 1000).count();
            double p99 = at(took, .99);
            say("  화면 %,5d개  p50 %6.1fms  p99 %6.1fms  1초 넘음 %5.1f%%  원본 %,5.0f번  %s", load, at(took, .5), p99, 100.0 * slow / took.length, db.asked().sum() / (double) SECONDS, p99 <= 50 ? "지킴" : "넘음");
        }
        pause(500);
    }
    static double at(double[] a, double p) { return a[(int) Math.min(a.length - 1, a.length * p)]; }

    /** 정한 시각마다 화면 하나씩. 온 때부터 재요. 2초 안에 안 끝나면 그만둬요. */
    static double[] run(City city, Shape s, int perSecond, AtomicInteger failed) throws Exception {
        int n = perSecond * SECONDS; var took = new double[n]; Arrays.fill(took, 9_999); var r = new Random(47); long start = System.nanoTime();
        var pool = Executors.newVirtualThreadPerTaskExecutor(); var done = new CountDownLatch(n);
        for (int v = 0; v < n; v++) {
            int me = v; var tiles = City.tiles(GRID, city.look(r, 1)); long due = start + v * 1_000_000_000L / perSecond;
            for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, (int) Math.min(999_999, left - 100_000)); else Thread.onSpinWait();
            pool.submit(() -> { try { s.show(tiles); } catch (RuntimeException e) { if (failed != null) failed.incrementAndGet(); } finally { took[me] = (System.nanoTime() - due) / 1e6; done.countDown(); } });
        }
        done.await(8, TimeUnit.SECONDS); pool.shutdownNow(); pool.awaitTermination(5, TimeUnit.SECONDS); Arrays.sort(took); return took;
    }
}
