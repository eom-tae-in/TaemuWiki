package bike.map;

import bike.Circuit;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/** 서버들이 함께 쓰는 지도 조각. 위치와 수량을 다른 키에 담아 저마다의 속도로 만료시켜요. */
@Component
public class MapCache {
    static final Duration PLACE_LIFE = Duration.ofHours(24), COUNT_LIFE = Duration.ofSeconds(60);
    private static final TypeReference<List<Place>> PLACES = new TypeReference<>() { };
    private static final TypeReference<Counts> COUNTS = new TypeReference<>() { };
    private final StringRedisTemplate redis; private final Circuit circuit = new Circuit(5, 500);
    private final JsonMapper json = JsonMapper.builder().build();
    public MapCache(StringRedisTemplate redis) { this.redis = redis; }

    // #region keys
    /** 모양이 바뀌면 v1을 v2로. 옛 서버와 새 서버가 서로의 값을 잘못 읽지 않아요. */
    static String place(String tenant, String tile) {
        return "lab05:" + tenant + ":map:place:v1:" + tile;
    }
    static String count(String tenant, String tile) {
        return "lab05:" + tenant + ":map:count:v1:" + tile;
    }
    // #endregion

    public Map<String, List<Place>> places(String tenant, List<String> tiles) { return read(tiles, t -> place(tenant, t), PLACES); }
    public Map<String, Counts> counts(String tenant, List<String> tiles)      { return read(tiles, t -> count(tenant, t), COUNTS); }
    public void savePlaces(String tenant, Map<String, List<Place>> all) { save(all, t -> place(tenant, t), PLACE_LIFE); }
    public void saveCounts(String tenant, Map<String, Counts> all)      { save(all, t -> count(tenant, t), COUNT_LIFE); }

    // #region read
    /** 왕복 한 번. Redis가 안 되면 빈 답이고, 부르는 쪽은 원본으로 가요. */
    private <T> Map<String, T> read(List<String> tiles, java.util.function.UnaryOperator<String> key, TypeReference<T> type) {
        var found = new HashMap<String, T>();
        List<String> got = circuit.call(() -> redis.opsForValue().multiGet(tiles.stream().map(key).toList()));
        if (got != null) for (int i = 0; i < tiles.size(); i++)
            if (got.get(i) != null) found.put(tiles.get(i), json.readValue(got.get(i), type));
        return found;
    }
    // #endregion

    /** 여러 조각을 왕복 한 번에 담아요. 못 담아도 답은 이미 있으니 그냥 넘어가요. */
    private void save(Map<String, ?> all, java.util.function.UnaryOperator<String> key, Duration life) {
        circuit.call(() -> redis.executePipelined((org.springframework.data.redis.core.RedisCallback<Object>) c -> {
            all.forEach((tile, v) -> c.stringCommands().setEx(key.apply(tile).getBytes(StandardCharsets.UTF_8), life.toSeconds(), json.writeValueAsBytes(v)));
            return null;
        }));
    }
}
