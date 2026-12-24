package ch44;

import bike.map.*;
import bike.sample.Town;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 정해 둔 예산을 진짜 서비스 코드로 재요. 서버 두 대에 1초에 화면 400개, 자전거는 1초에 30대씩 바뀌어요. */
public class Budget {
    static final int VIEWS = 400, CHANGES = 30, SECONDS = 10; static final Grid GRID = MapView.GRID;

    public static void main(String[] args) throws Exception {
        try (var city = new City("rd44b", 10, GRID)) {
            var maps = List.of(city.server().getBean(MapView.class), city.server().getBean(MapView.class));
            long empty = stats(city)[1]; var counted = new ArrayList<Stations>(); city.servers().subList(0, 2).forEach(a -> counted.add(a.getBean(Stations.class)));
            var cold = run(city, maps, 1);                        // 켠 직후의 1초. 예산은 그다음부터 재요
            say("켠 직후 1초: 화면 %d개, p99 %.0fms, 빈칸 %d칸", cold.n, at(cold.took, .99), cold.holes.get());
            for (var s : counted) s.asked().reset(); long[] c0 = stats(city);
            var x = run(city, maps, SECONDS); long[] c1 = stats(city); long db = counted.stream().mapToLong(s -> s.asked().sum()).sum(); int n = x.n;
            say("그 뒤 %d초: 화면 %,d개, 서버 2대", SECONDS, n);
            line("화면 하나의 키", 12, x.keys[n - 1], "가장 많음 %.0f개, 평균 %.1f개", x.keys[n - 1], Arrays.stream(x.keys).average().orElse(0));
            line("Redis 왕복", 1, (c1[0] - c0[0]) / (double) n, "화면 하나에 평균 %.2f번", (c1[0] - c0[0]) / (double) n);
            line("응답 크기", 6_000, at(x.bytes, .99), "p99 %,.0f바이트", at(x.bytes, .99));
            line("값의 나이(초)", 5, x.age[n - 1], "가장 오래된 것 %.1f초", x.age[n - 1]);
            line("원본 조회", 100, db / (double) SECONDS, "1초에 %.1f번", db / (double) SECONDS);
            line("화면의 시간(ms)", 50, at(x.took, .99), "p50 %.1fms, p99 %.1fms", at(x.took, .5), at(x.took, .99));
            line("빈칸", 0, x.holes.get(), "%d칸", x.holes.get());
            long l1 = near(city), mem = c1[1] - empty;
            line("서버마다 메모리", 20_000_000, l1, "%.1fMB (조각 165개의 위치와 수량)", l1 / 1e6);
            line("Redis 메모리", 5_000_000, mem, "%.2fMB", mem / 1e6);
        }
    }
    static class Run { int n; double[] keys, bytes, age, took; final AtomicInteger holes = new AtomicInteger(); }
    static final JsonMapper json = JsonMapper.builder().build();
    static Run run(City city, List<MapView> maps, int seconds) throws Exception {
        var x = new Run(); int n = x.n = VIEWS * seconds; x.keys = new double[n]; x.bytes = new double[n]; x.age = new double[n]; x.took = new double[n];
        var r = new Random(44); var cr = new Random(7); long start = System.nanoTime();
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            pool.submit(() -> { for (int i = 0; i < CHANGES * seconds; i++) { HowFresh.until(start + i * 1_000_000_000L / CHANGES);
                city.db.update("UPDATE bike SET bike_state = IF(bike_state = 'HELD', 'AVAILABLE', 'HELD'), version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ?", Town.bike(cr.nextInt(Town.BIKES))); } return null; });
            for (int v = 0; v < n; v++) {
                int me = v; var tiles = City.tiles(GRID, city.look(r, 1)); long due = start + v * 1_000_000_000L / VIEWS; HowFresh.until(due);
                pool.submit(() -> {
                    var got = maps.get(me % 2).counts("A", tiles); x.took[me] = (System.nanoTime() - due) / 1e6;
                    x.keys[me] = tiles.size(); x.bytes[me] = json.writeValueAsBytes(got).length; x.holes.addAndGet(tiles.size() - got.size());
                    x.age[me] = got.values().stream().mapToLong(Counts::age).max().orElse(0) / 1000.0; return null;
                });
            }
        }
        for (var a : List.of(x.keys, x.bytes, x.age, x.took)) Arrays.sort(a);
        return x;
    }
    static double at(double[] a, double p) { return a[(int) Math.min(a.length - 1, a.length * p)]; }
    static void line(String what, double most, double got, String told, Object... args) { say("%s 예산 %,10.0f   %s   %s", pad(what, 17), most, got <= most ? "지킴" : "넘음", String.format(told, args)); }
    static long[] stats(City c) { String s = c.lab.cmd().info("commandstats"), m = c.lab.cmd().info("memory"); long calls = 0; var f = java.util.regex.Pattern.compile("cmdstat_(mget|get|set|setex):calls=(\\d+)").matcher(s); while (f.find()) if (f.group(1).equals("mget")) calls += Long.parseLong(f.group(2)); int p = m.indexOf("used_memory:") + 12; return new long[]{calls, Long.parseLong(m.substring(p, m.indexOf('\r', p)))}; }
    /** 모든 조각을 서버 안에 담았을 때 힙이 늘어난 만큼. */
    static long near(City city) {
        var tiles = new TreeSet<String>(); for (int i = 0; i < Town.STATIONS; i++) tiles.add(GRID.of(city.town.lat[i], city.town.lon[i]));
        var source = city.servers().getFirst().getBean(Stations.class); long before = used();
        var kept = new Object[]{source.places("A", tiles), source.counts("A", tiles)}; long after = used(); check(kept.length == 2, "담아 둠"); return after - before;
    }
    static long used() { for (int i = 0; i < 4; i++) { System.gc(); pause(50); } var rt = Runtime.getRuntime(); return rt.totalMemory() - rt.freeMemory(); }
}
