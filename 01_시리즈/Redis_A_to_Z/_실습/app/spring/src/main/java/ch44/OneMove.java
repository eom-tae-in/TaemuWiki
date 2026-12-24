package ch44;

import bike.map.*;
import bike.sample.Town;
import io.lettuce.core.GeoArgs;
import io.lettuce.core.GeoSearch;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;

import static lab.Lab.*;

/** 지도를 한 번 열고, 옆으로 조금 밀어요. 담는 모양 셋이 키 몇 개, 왕복 몇 번, 몇 바이트를 쓰나요? */
public class OneMove {
    static final JsonMapper json = JsonMapper.builder().build();
    static final Grid GRID = MapView.GRID;

    public static void main(String[] args) {
        try (var city = new City("rd44m", 4, GRID)) {
            var redis = city.lab.cmd(); var app = city.server(); var source = app.getBean(Stations.class);
            var tiles = new TreeSet<String>(); for (int i = 0; i < Town.STATIONS; i++) tiles.add(GRID.of(city.town.lat[i], city.town.lon[i]));
            var places = source.places("A", tiles); var counts = source.counts("A", tiles);
            record One(String name, double lat, double lon, int bikes, String region) { }
            for (String t : tiles) {                                       // 세 모양을 같은 내용으로 채워요
                var both = new TreeMap<String, One>();
                for (Place p : places.get(t)) both.put(p.id(), new One(p.name(), p.lat(), p.lon(), counts.get(t).bikes().get(p.id()), "OPEN"));
                both.forEach((id, one) -> { redis.set("lab05:A:one:" + id, json.writeValueAsString(one)); redis.geoadd("lab05:A:geo", one.lon(), one.lat(), id); });
                redis.set("lab05:A:both:" + t, json.writeValueAsString(both));
                redis.set("lab05:A:place:" + t, json.writeValueAsString(places.get(t)));
                redis.set("lab05:A:count:" + t, json.writeValueAsString(counts.get(t)));
            }
            var r = new Random(4); int n = 200; long[][] sum = new long[3][6];   // 키, 왕복, 바이트 (열 때, 밀 때)
            for (int i = 0; i < n; i++) {
                var open = city.look(r, 1); var moved = City.move(open, 0.3);
                var had = new HashSet<>(City.tiles(GRID, open));
                for (int step = 0; step < 2; step++) {
                    var s = step == 0 ? open : moved; var need = City.tiles(GRID, s); final int st = step;
                    one(sum[0], step, city, () -> {                        // 대여소마다 키 하나
                        var ids = redis.geosearch("lab05:A:geo", GeoSearch.fromCoordinates((s.west() + s.east()) / 2, (s.south() + s.north()) / 2), GeoSearch.byBox(3.0, 3.0, GeoArgs.Unit.km));
                        if (ids.isEmpty()) return new int[]{1, 1};
                        redis.mget(ids.stream().map(id -> "lab05:A:one:" + id).toArray(String[]::new)); return new int[]{1 + ids.size(), 2};
                    });
                    one(sum[1], step, city, () -> { redis.mget(names("both", need)); return new int[]{need.size(), 1}; });
                    one(sum[2], step, city, () -> {                        // 위치는 처음 본 조각만
                        var fresh = st == 0 ? need : need.stream().filter(t -> !had.contains(t)).toList();
                        var keys = new ArrayList<>(List.of(names("count", need))); keys.addAll(List.of(names("place", fresh)));
                        redis.mget(keys.toArray(String[]::new)); return new int[]{keys.size(), 1};
                    });
                }
            }
            String[] title = {"대여소마다 키 하나", "조각에 모두 함께", "위치와 수량을 나눔"};
            for (int k = 0; k < 3; k++) say("%s 열 때  키 %4.1f개  왕복 %d번  %,6d바이트\n%s 밀 때  키 %4.1f개  왕복 %d번  %,6d바이트", pad(title[k], 19),
                    sum[k][0] / (double) n, Math.round(sum[k][1] / (double) n), sum[k][2] / n, pad("", 19), sum[k][3] / (double) n, Math.round(sum[k][4] / (double) n), sum[k][5] / n);
            String busy = tiles.stream().max(Comparator.comparingInt(t -> places.get(t).size())).orElseThrow();
            say("붐비는 조각 하나(대여소 %d곳)에서 자전거 한 대가 나가면 다시 쓰는 값", places.get(busy).size());
            for (String kind : List.of("both", "count")) say("   %s %,d바이트", kind.equals("both") ? "조각에 모두 함께  " : "위치와 수량을 나눔", redis.strlen("lab05:A:" + kind + ":" + busy));
            say("지역이 '점검 중'으로 바뀌면 고칠 키: 조각에 넣었다면 %d개, 따로 두면 1개", tiles.size());
        }
    }
    interface Ask { int[] go(); }
    static String[] names(String kind, List<String> tiles) { return tiles.stream().map(t -> "lab05:A:" + kind + ":" + t).toArray(String[]::new); }
    static long out(City c) { String s = c.lab.cmd().info("stats"); int p = s.indexOf("total_net_output_bytes:") + 23; return Long.parseLong(s.substring(p, s.indexOf('\r', p))); }
    static long infoCost = -1;
    static void one(long[] sum, int step, City c, Ask ask) {
        if (infoCost < 0) { long a = out(c), b = out(c); infoCost = b - a; }                // INFO의 답도 세어지니 빼요
        long before = out(c); int[] did = ask.go(); long bytes = out(c) - before - infoCost;
        sum[step * 3] += did[0]; sum[step * 3 + 1] += did[1]; sum[step * 3 + 2] += bytes;
    }
}
