package ch18;

import java.util.Map;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** 같은 키를 찾는 요청을 하나로 합쳐요. 원본에는 한 명만 가고, 나머지는 그 답을 함께 받아요. */
public class SingleFlight<T> {
    // #region flight
    private final Map<String, CompletableFuture<T>> going = new ConcurrentHashMap<>();
    private final Executor readers;                       // 원본을 읽는 일꾼. 수가 곧 원본의 한도예요
    public SingleFlight(Executor readers) { this.readers = readers; }

    public T get(String key, Supplier<T> load, long waitMs) throws Exception {
        var mine = new CompletableFuture<T>();
        var first = going.putIfAbsent(key, mine);
        if (first == null) {                              // 내가 첫 요청이에요
            readers.execute(() -> {                       // 부른 사람이 떠나도 읽기는 이어져요
                try { mine.complete(load.get()); }
                catch (Throwable t) { mine.completeExceptionally(t); }   // 실패도 함께 받아요
                finally { going.remove(key, mine); }      // 끝나면 다음 요청은 새로 읽어요
            });
            first = mine;
        }
        return first.get(waitMs, TimeUnit.MILLISECONDS);  // 끝없이 기다리지 않아요
    }
    // #endregion
}
