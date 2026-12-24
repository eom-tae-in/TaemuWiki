package ch44;

import bike.map.*;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

import static lab.Lab.*;

/** 지도를 멀리서 보면 조각이 얼마나 늘어날까요? 조각을 모두 읽는 길과, 지역 합계 하나를 읽는 길이에요. */
public class ZoomOut {
    public static void main(String[] args) {
        try (var city = new City("rd44z", 4, MapView.GRID)) {
            var app = city.server(); var map = app.getBean(MapView.class); var wide = app.getBean(Wide.class); var shared = app.getBean(MapCache.class); var source = app.getBean(Stations.class);
            var json = JsonMapper.builder().build(); var r = new Random(4);
            for (double zoom : new double[]{1, 2, 4, 8}) {
                var tiles = City.tiles(MapView.GRID, city.look(r, zoom)); if (shared.counts("A", tiles).size() < tiles.size()) shared.saveCounts("A", source.counts("A", tiles));
                shared.counts("A", tiles); long t = System.nanoTime(); var got = shared.counts("A", tiles); double ms = (System.nanoTime() - t) / 1e6;
                String said; try { map.counts("A", tiles); said = "조각으로 보여 줌"; } catch (MapView.TooWide e) { said = "거절. 지역 합계로"; }
                say("가로 %2.0fkm   조각 %3d개   %,7d바이트   %s", 3 * zoom, tiles.size(), json.writeValueAsBytes(got).length, said);
            }
            wide.sums("A"); long db = source.asked().sum(); var s = wide.sums("A");
            say("지역 합계      키 1개      %,7d바이트   조각 %d개의 숫자, 다시 물으면 원본 %d번", json.writeValueAsBytes(s).length, s.tiles().size(), source.asked().sum() - db);
        }
    }
}
