package ch06;

import io.lettuce.core.GeoArgs;
import io.lettuce.core.GeoCoordinates;
import io.lettuce.core.GeoSearch;
import io.lettuce.core.api.sync.RedisCommands;
import lab.Lab;

import java.util.ArrayList;
import java.util.List;

import static lab.Lab.*;

/** 가장 가까운 곳과 빌릴 수 있는 가장 가까운 곳은 달라요. */
public class NearestAvailable {
    record Found(String station, double meters, int bikes) {
        @Override public String toString() { return "%s %.0fm %d대".formatted(station, meters, bikes); }
    }
    static final String GEO = "lab05:{A}:geo", LEFT = "lab05:{A}:available";

    public static void main(String[] args) {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.geoadd(GEO, 127.0000, 37.5000, "S1");
            redis.geoadd(GEO, 127.0010, 37.5000, "S2");
            redis.geoadd(GEO, 127.0100, 37.5000, "S3");
            redis.hset(LEFT, java.util.Map.of("S1", "0", "S2", "1", "S3", "7"));

            say("반경 150m 안: %s", near(redis, 150, 10));
            say("빌릴 수 있는 곳만: %s", near(redis, 150, 10).stream().filter(f -> f.bikes > 0).toList());

            redis.hset(LEFT, "S2", "0");
            say("");
            say("S2도 0대가 되면");
            var naive = near(redis, 5000, 2).stream().filter(f -> f.bikes > 0).toList();
            say("  가까운 2곳을 고른 뒤 거르기: %s", naive);
            check(naive.isEmpty(), "먼저 자르면 뒤의 대여소를 못 봐요");
            var wide = bookable(redis, 2);
            say("  모자라면 더 넓게 다시 찾기: %s", wide);
            check("S3", wide.getFirst().station, "세 번째 대여소를 찾아요");
        }
    }

    // #region near
    static List<Found> near(RedisCommands<String, String> redis,
                            double meters, int count) {
        var here = GeoSearch.<String>fromCoordinates(127.0, 37.5);  // 경도, 위도
        var stations = redis.geosearch(GEO, here,
                GeoSearch.byRadius(meters, GeoArgs.Unit.m),
                new GeoArgs().withDistance().asc().withCount(count));
        if (stations.isEmpty()) return List.of();
        var names = stations.stream().map(w -> w.getMember()).toArray(String[]::new);
        var left = redis.hmget(LEFT, names);                              // 수량은 따로 읽어요
        var out = new ArrayList<Found>();
        for (int i = 0; i < names.length; i++)
            out.add(new Found(names[i], stations.get(i).getDistance(),
                    Integer.parseInt(left.get(i).getValueOrElse("0"))));
        return out;
    }
    // #endregion

    // #region wider
    static List<Found> bookable(RedisCommands<String, String> redis, int want) {
        for (int count = want; ; count *= 2) {
            var all = near(redis, 5_000, count);
            var ok = all.stream().filter(f -> f.bikes > 0).limit(want).toList();
            if (ok.size() == want || all.size() < count) return ok;       // 다 찾았거나 더 없거나
        }
    }
    // #endregion
}
