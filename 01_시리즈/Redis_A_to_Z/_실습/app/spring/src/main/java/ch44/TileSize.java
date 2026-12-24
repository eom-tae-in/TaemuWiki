package ch44;

import bike.map.Grid;
import bike.sample.Town;

import java.util.*;

import static lab.Lab.*;

/** 조각을 크게 자를까요, 작게 자를까요? 1초에 100명이 1분 동안 지도를 봐요. 시계는 계산으로 돌려요. */
public class TileSize {
    static final int PER_SECOND = 100, SECONDS = 60; static final long FRESH = 3_000;

    public static void main(String[] args) {
        var town = new Town(44); double inside = 0;
        for (int cut : new int[]{200, 100, 50, 25}) {
            var grid = new Grid(cut); var r = new Random(44);
            var stations = new HashMap<String, Integer>();
            for (int i = 0; i < Town.STATIONS; i++) stations.merge(grid.of(town.lat[i], town.lon[i]), 1, Integer::sum);
            var readAt = new HashMap<String, Long>();                 // 조각마다 마지막으로 원본에서 읽은 때
            long keys = 0, got = 0, shown = 0, filled = 0; int views = PER_SECOND * SECONDS, trips = 0;
            for (int v = 0; v < views; v++) {
                int i = r.nextInt(Town.STATIONS); double lat = town.lat[i] + (r.nextDouble() - 0.5) * 0.02, lon = town.lon[i] + (r.nextDouble() - 0.5) * 0.02;
                var s = new City.Screen(lat - City.TALL / 2, lon - City.WIDE / 2, lat + City.TALL / 2, lon + City.WIDE / 2);
                long now = v * 1000L / PER_SECOND; boolean miss = false;
                for (String t : City.tiles(grid, s)) {
                    keys++; got += stations.getOrDefault(t, 0);
                    Long at = readAt.get(t);
                    if (at == null || now - at > FRESH) { readAt.put(t, now); filled++; miss = true; }
                }
                if (miss) trips++;
                for (int k = 0; k < Town.STATIONS; k++) if (s.has(town.lat[k], town.lon[k])) shown++;
            }
            say("한 칸 %.3f도  화면당 키 %5.1f개  받은 대여소 %5.1f곳  원본에 가는 화면 %4.1f%%", 1.0 / cut, keys / (double) views, got / (double) views, 100.0 * trips / views);
            inside = shown / (double) views;
        }
        say("화면 안의 대여소는 평균 %.1f곳", inside);
    }
}
