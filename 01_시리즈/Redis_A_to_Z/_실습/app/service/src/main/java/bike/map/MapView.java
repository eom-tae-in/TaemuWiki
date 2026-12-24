package bike.map;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 지도 화면 하나를 서버 안, Redis, 원본 순서로 채워요. 표시용이에요. 대여 승인은 이 값을 안 봐요. */
@Component
public class MapView {
    public static final Grid GRID = new Grid(50);
    public static final int MOST_TILES = 24;
    public static final long FRESH = 3_000;                    // 이보다 오래됐으면 새로 읽어요
    static final long WAIT = 300;

    /** 화면이 너무 넓어요. 이때는 조각이 아니라 지역 합계를 보여 줘요. */
    public static class TooWide extends RuntimeException { public TooWide(int n) { super("조각 " + n + "개"); } }

    private final Stations source; private final MapCache shared;
    private final int direct;                                  // Redis를 빼 보는 비율(%). 47장
    private final Semaphore seats;                             // 원본에 함께 갈 수 있는 사람 수(42장)
    private final Cache<String, Counts> near;                  // 서버 안에서는 1초만
    private final Cache<String, List<Place>> nearPlaces = Caffeine.newBuilder().maximumSize(5_000).expireAfterWrite(Duration.ofMinutes(10)).build();
    private final ConcurrentHashMap<String, CompletableFuture<Counts>> busy = new ConcurrentHashMap<>();
    public MapView(Stations source, MapCache shared, @Value("${bike.map.db-seats:4}") int seats, @Value("${bike.map.near:1s}") Duration nearLife, @Value("${bike.map.direct:0}") int direct) {
        this.source = source; this.shared = shared; this.seats = new Semaphore(seats); this.direct = direct;
        this.near = Caffeine.newBuilder().maximumSize(5_000).expireAfterWrite(nearLife).build();
    }

    // #region counts
    /** 조각마다의 수량. 못 구한 조각은 답에서 빠져요. 화면은 그 칸을 "확인 중"으로 그려요. */
    public Map<String, Counts> counts(String tenant, List<String> tiles) {
        if (tiles.size() > MOST_TILES) throw new TooWide(tiles.size());
        var found = new HashMap<String, Counts>();
        for (String t : tiles) {                               // 1. 내 서버 안
            Counts c = near.getIfPresent(tenant + t);
            if (c != null) found.put(t, c);
        }
        var rest = tiles.stream().filter(t -> !found.containsKey(t)).toList();
        if (rest.isEmpty()) return found;
        if (!skip()) found.putAll(shared.counts(tenant, rest));   // 2. Redis, 왕복 한 번
        var due = rest.stream().filter(t -> !found.containsKey(t)
                || found.get(t).age() > FRESH).toList();
        if (!due.isEmpty()) refresh(tenant, due, found);       // 3. 원본, 자리가 있을 때만
        for (String t : rest)
            if (found.containsKey(t)) near.put(tenant + t, found.get(t));
        return found;
    }
    // #endregion

    // #region refresh
    /** 같은 조각은 한 명만 읽으러 가요. 옛값이 있으면 기다리지 않고 그것을 써요. */
    private void refresh(String tenant, List<String> due, Map<String, Counts> found) {
        var mine = due.stream().filter(t ->
                busy.putIfAbsent(tenant + t, new CompletableFuture<>()) == null).toList();
        Map<String, Counts> fresh = Map.of();
        try {
            boolean canWait = !found.keySet().containsAll(mine);   // 보여 줄 옛값이 없어요
            if (!mine.isEmpty() && seat(canWait ? WAIT : 0)) try {
                fresh = source.counts(tenant, mine);
                shared.saveCounts(tenant, fresh);
                found.putAll(fresh);
            } catch (DataAccessException down) { /* 옛값으로 버텨요 */ }
            finally { seats.release(); }
        } finally {
            for (String t : mine) busy.remove(tenant + t).complete(fresh.get(t));
        }
        for (String t : due) if (!found.containsKey(t) && !mine.contains(t)) {   // 남이 읽는 중
            var other = busy.get(tenant + t);
            Counts c = other == null ? shared.counts(tenant, List.of(t)).get(t)
                    : other.copy().completeOnTimeout(null, WAIT, TimeUnit.MILLISECONDS).join();
            if (c != null) found.put(t, c);
        }
    }
    // #endregion
    private boolean skip() { return ThreadLocalRandom.current().nextInt(100) < direct; }
    private boolean seat(long waitMs) {
        try { return seats.tryAcquire(waitMs, TimeUnit.MILLISECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
    }

    /** 위치. 하루 동안 그대로예요. */
    public Map<String, List<Place>> places(String tenant, List<String> tiles) {
        if (tiles.size() > MOST_TILES) throw new TooWide(tiles.size());
        var found = new HashMap<String, List<Place>>();
        for (String t : tiles) { var p = nearPlaces.getIfPresent(tenant + t); if (p != null) found.put(t, p); }
        for (int step = 0; step < 2; step++) {
            var rest = tiles.stream().filter(t -> !found.containsKey(t)).toList();
            if (rest.isEmpty()) break;
            var more = step == 0 ? shared.places(tenant, rest) : source.places(tenant, rest);
            if (step == 1) shared.savePlaces(tenant, more);
            more.forEach((t, p) -> { found.put(t, p); nearPlaces.put(tenant + t, p); });
        }
        return found;
    }
}
