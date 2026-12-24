package ch47;

import bike.approval.*;
import bike.map.*;
import bike.sample.Town;
import ch44.City;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 서버 안 캐시만으로는 모자랄까요? 1초에 화면 1,600개를 서버 1대와 8대가 나눠 받고, 옆에서 승인이 1초에 200건씩 와요. */
public class ManyServers {
    public static void main(String[] args) throws Exception {
        for (int servers : new int[]{1, 8}) {
            say("앱 서버 %d대", servers);
            for (int direct : new int[]{100, 0})
                try (var city = new City("rd47n", 4, MapView.GRID)) {
                    var maps = new ArrayList<MapView>(); var dbs = new ArrayList<Stations>();
                    for (int i = 0; i < servers; i++) { var app = city.server("bike.map.direct=" + direct); maps.add(app.getBean(MapView.class)); dbs.add(app.getBean(Stations.class)); }
                    var turn = new AtomicInteger(); var holes = new AtomicInteger(); var tiles = new AtomicInteger();
                    WhereItBreaks.Shape any = t -> { var got = maps.get(turn.getAndIncrement() % servers).counts("A", t); tiles.addAndGet(t.size()); holes.addAndGet(t.size() - got.size()); return got; };
                    WhereItBreaks.run(city, any, 800, null); dbs.forEach(d -> d.asked().reset()); holes.set(0); tiles.set(0);        // 몸풀기
                    var rides = city.servers().getFirst().getBean(ApprovalService.class); city.db.run("INSERT IGNORE INTO rider VALUES ('A','U1')");
                    var asks = new ConcurrentLinkedQueue<Double>(); var beside = Thread.ofPlatform().start(() -> approvals(rides, asks));
                    double[] took = WhereItBreaks.run(city, any, 1600, null); beside.join(); double[] a = asks.stream().mapToDouble(Double::doubleValue).sorted().toArray();
                    say("  %s 지도 p99 %5.1fms, 빈칸 %.1f%%, 원본 1초에 %,4.0f번  승인 p99 %5.1fms", pad(direct == 100 ? "서버 안 캐시만" : "서버 안과 Redis", 16), WhereItBreaks.at(took, .99), 100.0 * holes.get() / tiles.get(), dbs.stream().mapToLong(d -> d.asked().sum()).sum() / (double) WhereItBreaks.SECONDS, WhereItBreaks.at(a, .99));
                }
        }
    }
    static void approvals(ApprovalService rides, Queue<Double> took) {
        long start = System.nanoTime(); var r = new Random(5);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 200 * WhereItBreaks.SECONDS; i++) {
                long due = start + i * 5_000_000L; String bike = Town.bike(r.nextInt(Town.BIKES)), key = "k" + i; for (long left; (left = due - System.nanoTime()) > 0; ) java.util.concurrent.locks.LockSupport.parkNanos(left);
                pool.submit(() -> { rides.approve(new ApprovalService.Command("A", "U1", key, bike)); took.add((System.nanoTime() - due) / 1e6); });
            }
        }
    }
}
