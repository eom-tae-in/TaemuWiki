package ch44;

import bike.map.*;
import bike.sample.Town;
import boot.Boot;
import lab.*;
import org.springframework.context.ConfigurableApplicationContext;

import java.nio.file.*;
import java.util.*;

/** 지도 실험이 함께 쓰는 도시. 일회용 Redis와 새 데이터베이스에 대여소 2,700곳을 넣어요. */
public final class City implements AutoCloseable {
    public record Screen(double south, double west, double north, double east) {
        public boolean has(double lat, double lon) { return lat >= south && lat <= north && lon >= west && lon <= east; }
    }
    public static final double TALL = 0.027, WIDE = 0.034;           // 화면 하나. 가로세로 약 3km
    public final Lab lab = Lab.redis(); public final Db db; public final Town town = new Town(44);
    private final List<ConfigurableApplicationContext> apps = new ArrayList<>();

    public City(String schema, int pool, Grid grid) {
        db = Db.mysql(schema, pool);
        try { db.run(Files.readString(Path.of("app/service/src/main/resources/schema.sql"))); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        db.run(town.sql("A", grid));
    }
    public ConfigurableApplicationContext server(String... props) {
        var all = new ArrayList<>(List.of("spring.data.redis.timeout=200ms", "spring.data.redis.connect-timeout=200ms", "bike.relay.on=false")); all.addAll(List.of(props));
        var app = Boot.start(lab.port, db, bike.BikeApplication.class, all.toArray(String[]::new)); apps.add(app); return app;
    }
    /** 사람은 대여소가 많은 곳을 더 자주 봐요. */
    public Screen look(Random r, double zoom) {
        int i = r.nextInt(Town.STATIONS); double lat = town.lat[i] + (r.nextDouble() - 0.5) * 0.02, lon = town.lon[i] + (r.nextDouble() - 0.5) * 0.02;
        return new Screen(lat - TALL * zoom / 2, lon - WIDE * zoom / 2, lat + TALL * zoom / 2, lon + WIDE * zoom / 2);
    }
    public static Screen move(Screen s, double part) { double w = (s.east - s.west) * part; return new Screen(s.south, s.west + w, s.north, s.east + w); }
    public static List<String> tiles(Grid g, Screen s) { return g.cover(s.south, s.west, s.north, s.east); }
    public static int at(double[] sorted, double p) { return (int) Math.min(sorted.length - 1, Math.floor(sorted.length * p)); }
    public List<ConfigurableApplicationContext> servers() { return apps; }
    @Override public void close() { for (var a : apps) a.close(); db.close(); lab.close(); }
}
