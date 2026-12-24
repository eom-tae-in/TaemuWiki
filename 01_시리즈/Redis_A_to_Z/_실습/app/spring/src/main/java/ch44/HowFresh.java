package ch44;

import bike.map.*;
import bike.sample.Town;
import lab.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static lab.Lab.*;

/** 수량을 언제 새로 읽을까요? 3초마다, 바뀔 때마다, 둘 다를 같은 손님과 같은 변경으로 견줘요. */
public class HowFresh {
    static final int VIEWS = 200, SECONDS = 6;                 // 1초에 화면 200개
    static final JsonMapper json = JsonMapper.builder().build(); static final Grid GRID = MapView.GRID;

    public static void main(String[] args) throws Exception {
        try (var city = new City("rd44f", 10, GRID)) {
            var app = city.server(); var redis = app.getBean(StringRedisTemplate.class); var source = app.getBean(Stations.class);
            for (int changes : new int[]{30, 300}) {
                say("1초에 자전거 %d대가 바뀔 때", changes);
                run("3초마다 새로", city, redis, source, changes, 3, false);
                run("바뀌면 지우기", city, redis, source, changes, 60, true);
                run("둘 다", city, redis, source, changes, 3, true);
            }
        }
    }

    static void run(String title, City city, StringRedisTemplate redis, Stations source, int changes, int life, boolean drop) throws Exception {
        city.lab.cmd().flushall(); source.asked().reset(); var r = new Random(44);        // 이 실험이 띄운 일회용 서버
        var changed = new ConcurrentHashMap<String, ConcurrentLinkedDeque<Long>>();       // 조각마다 바뀐 때
        var wrong = new ConcurrentLinkedQueue<Long>(); var screens = new AtomicInteger(); var stale = new AtomicInteger();
        long start = System.nanoTime(); int n = VIEWS * SECONDS;
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            pool.submit(() -> {
                var cr = new Random(7);
                for (int i = 0; i < changes * SECONDS; i++) {
                    until(start + i * 1_000_000_000L / changes);
                    int bike = cr.nextInt(Town.BIKES), k = Town.stationOf(bike); String tile = GRID.of(city.town.lat[k], city.town.lon[k]);
                    city.db.update("UPDATE bike SET bike_state = IF(bike_state = 'HELD', 'AVAILABLE', 'HELD'), version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ?", Town.bike(bike));
                    changed.computeIfAbsent(tile, t -> new ConcurrentLinkedDeque<>()).add(System.currentTimeMillis());
                    if (drop) redis.delete(key(tile));
                }
                return null;
            });
            for (int v = 0; v < n; v++) {
                var tiles = City.tiles(GRID, city.look(r, 1)); until(start + v * 1_000_000_000L / VIEWS);
                pool.submit(() -> { long bad = view(tiles, redis, source, life, changed); screens.incrementAndGet(); if (bad >= 0) { stale.incrementAndGet(); wrong.add(bad); } return null; });
            }
        }
        var w = wrong.stream().mapToDouble(Long::doubleValue).sorted().toArray();
        say("   %s 원본 1초에 %5.1f번  옛값 섞인 화면 %4.1f%%  가장 긴 옛값 %3.1f초", pad(title, 14), source.asked().sum() / (double) SECONDS, 100.0 * stale.get() / screens.get(), w.length == 0 ? 0 : w[w.length - 1] / 1000);
    }
    static String key(String tile) { return "lab05:A:map:count:v1:" + tile; }

    /** 화면 하나. 바뀐 뒤에도 옛값을 보여 줬으면, 옛값이 된 지 몇 ms인지 돌려줘요. */
    static long view(List<String> tiles, StringRedisTemplate redis, Stations source, int life, Map<String, ConcurrentLinkedDeque<Long>> changed) {
        var got = redis.opsForValue().multiGet(tiles.stream().map(HowFresh::key).toList()); var all = new HashMap<String, Counts>(); var miss = new ArrayList<String>();
        for (int i = 0; i < tiles.size(); i++) if (got.get(i) == null) miss.add(tiles.get(i)); else all.put(tiles.get(i), json.readValue(got.get(i), Counts.class));
        if (!miss.isEmpty()) source.counts("A", miss).forEach((t, c) -> { all.put(t, c); redis.opsForValue().set(key(t), json.writeValueAsString(c), Duration.ofSeconds(life)); });
        long now = System.currentTimeMillis(), bad = -1;
        for (var e : all.entrySet()) for (long at : changed.getOrDefault(e.getKey(), new ConcurrentLinkedDeque<>())) if (at > e.getValue().at() && at < now) { bad = Math.max(bad, now - at); break; }
        return bad;
    }
    static void until(long due) throws InterruptedException { for (long left; (left = due - System.nanoTime()) > 0; ) if (left > 200_000) Thread.sleep(0, (int) Math.min(999_999, left - 100_000)); else Thread.onSpinWait(); }
}
