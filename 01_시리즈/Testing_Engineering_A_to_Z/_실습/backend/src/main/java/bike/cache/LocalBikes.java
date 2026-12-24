package bike.cache;

import bike.cache.BikeCache.Seen;

import java.time.*;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** 서버 메모리에 담아 두는 사본. "바뀌었다"는 알림을 받거나 5초가 지나면 버려요. */
public class LocalBikes {
    record Kept(Seen seen, Instant until) {}
    private final Map<String, Kept> kept = new ConcurrentHashMap<>();
    private final Clock clock;
    public LocalBikes(Clock clock) { this.clock = clock; }

    // #region local
    public Seen get(String bike, Supplier<Seen> origin) {
        Kept k = kept.get(bike);
        if (k == null || !clock.instant().isBefore(k.until())) {
            k = new Kept(origin.get(), clock.instant().plusSeconds(5));
            kept.put(bike, k);
        }
        return k.seen();
    }
    public void changed(String bike) { kept.remove(bike); }     // 알림을 받으면 버려요
    // #endregion
}
