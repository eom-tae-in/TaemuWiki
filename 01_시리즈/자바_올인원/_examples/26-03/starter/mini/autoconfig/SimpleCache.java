package mini.autoconfig;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** 연습용 캐시. */
public class SimpleCache {
    private final Map<String, Object> map = new ConcurrentHashMap<>();
    public int hits, misses;

    @SuppressWarnings("unchecked")
    public <T> T get(String key, Function<String, T> loader) {
        Object v = map.get(key);
        if (v != null) { hits++; return (T) v; }
        misses++;
        T t = loader.apply(key);
        map.put(key, t);
        return t;
    }
}
