package ch47;

import bike.map.*;
import bike.sample.Town;
import ch44.City;
import io.lettuce.core.RedisURI;
import io.lettuce.core.cluster.RedisClusterClient;
import lab.*;

import java.util.*;

import static lab.Lab.*;

/** 확장 구조. 지도 조각을 주 노드 셋에 나눠 담으면, 화면 하나가 명령 몇 번이 되나요? */
public class SplitMap {
    public static void main(String[] args) {
        var town = new Town(44); var tiles = new TreeSet<String>(); for (int i = 0; i < Town.STATIONS; i++) tiles.add(MapView.GRID.of(town.lat[i], town.lon[i]));
        try (var cluster = new Cluster(0, 0)) {
            var client = RedisClusterClient.create(RedisURI.create("127.0.0.1", cluster.nodes[0])); var redis = client.connect().sync();
            for (String shape : new String[]{"lab05:A:map:", "lab05:{A}:map:"}) {
                for (String t : tiles) redis.set(shape + t, "x".repeat(600));
                long[] before = calls(cluster); var r = new Random(44); int views = 500;
                for (int v = 0; v < views; v++) {
                    int i = r.nextInt(Town.STATIONS); double lat = town.lat[i] + (r.nextDouble() - 0.5) * 0.02, lon = town.lon[i] + (r.nextDouble() - 0.5) * 0.02;
                    redis.mget(City.tiles(MapView.GRID, new City.Screen(lat - City.TALL / 2, lon - City.WIDE / 2, lat + City.TALL / 2, lon + City.WIDE / 2)).stream().map(t -> shape + t).toArray(String[]::new));
                }
                long[] after = calls(cluster); long sum = 0; var share = new ArrayList<Long>(); for (int i = 0; i < 3; i++) { share.add(after[i] - before[i]); sum += after[i] - before[i]; }
                long all = sum; say("%s 화면 하나가 MGET %.1f번   노드마다 받은 몫 %s", pad(shape.contains("{") ? "지역을 태그로 묶음" : "조각마다 흩어짐", 19), sum / (double) views, share.stream().sorted(Comparator.reverseOrder()).map(s -> Math.round(100.0 * s / all) + "%").toList());
            }
            client.shutdown(0, 0, java.util.concurrent.TimeUnit.SECONDS);
        }
    }
    static long[] calls(Cluster c) { var out = new long[3]; for (int i = 0; i < 3; i++) for (String l : c.cli(c.nodes[i], "INFO", "commandstats").split("\n")) if (l.startsWith("cmdstat_mget:calls=")) out[i] = Long.parseLong(l.substring(19, l.indexOf(','))); return out; }
}
