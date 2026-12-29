package ch24;

import static lab.Lab.*;

import io.lettuce.core.RedisClient;
import java.util.*;

/** 같은 지도 조회 20,000건을 열쇠의 모양만 바꿔 진짜 Redis에 담아 봐요. */
public class KeyShape {
    // #region ask
    record Ask(int user, double lon, double lat) {}
    interface Key { String of(Ask a); }

    static final Key EXACT = a -> "exact:%f:%f".formatted(a.lon(), a.lat());
    static final Key TILE = a -> "tile:%d:%d".formatted(
        (int) (a.lon() * 100), (int) (a.lat() * 100));     // 가로세로 0.01도
    static final Key TILE_USER = a -> TILE.of(a) + ":U" + a.user();
    // #endregion
    public static void main(String[] args) {
        var random = new Random(24); var asks = new ArrayList<Ask>();
        for (int i = 0; i < 20_000; i++) {                       // 100칸의 도시. 요청의 절반은 중심가 네 칸에 몰려요
            boolean busy = random.nextInt(2) == 0;
            asks.add(new Ask(random.nextInt(5000), 127 + (busy ? 0.04 + random.nextDouble() * 0.02 : random.nextDouble() * 0.1), 37.5 + (busy ? 0.04 + random.nextDouble() * 0.02 : random.nextDouble() * 0.1)));
        }
        try (var link = RedisClient.create("redis://127.0.0.1:" + redisPort()).connect()) {
            var redis = link.sync();
            for (var e : new Object[][]{{"좌표 그대로", EXACT}, {"칸 + 사용자", TILE_USER}, {"칸", TILE}}) {
                redis.flushall(); int hit = 0;
                for (var a : asks) { var k = ((Key) e[1]).of(a); if (redis.get(k) != null) hit++; else redis.set(k, "x".repeat(200)); }
                say("%-10s 적중률 %5.1f%%   원본에 간 것 %,6d건   열쇠 %,6d개", e[0], 100.0 * hit / asks.size(), asks.size() - hit, redis.dbsize());
            }
        }
        System.exit(0);
    }
}
