import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * ⑦ 싱글톤·지연 초기화 → Stable Values(JDK 25 프리뷰, JEP 502). 이렇게 실행해요:
 *   java --enable-preview --source 25 StableLab.java
 * JDK 26부터는 이름과 API가 바뀐 프리뷰(Lazy Constants)라 이 코드는 JDK 25 전용이에요.
 */
public class StableLab {
    static final AtomicInteger CONFIG_LOADS = new AtomicInteger();

    record Config(String dbUrl, int poolSize) { }

    static Config loadConfig() {
        CONFIG_LOADS.incrementAndGet();
        try { Thread.sleep(50); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return new Config("jdbc:h2:mem:lab", 10);
    }

    static final Supplier<Config> CONFIG = StableValue.supplier(StableLab::loadConfig);

    static final AtomicInteger PAGE_LOADS = new AtomicInteger();
    static final List<String> PAGES = StableValue.list(5, i -> { PAGE_LOADS.incrementAndGet(); return "페이지" + i; });

    public static void main(String[] args) throws Exception {
        System.out.println("⑦ 싱글톤·지연 초기화 → Stable Values(프리뷰)");
        System.out.println("  시작 직후 설정을 읽은 횟수: " + CONFIG_LOADS.get());
        CountDownLatch go = new CountDownLatch(1);
        Thread[] ts = new Thread[8];
        Config[] seen = new Config[8];
        for (int i = 0; i < 8; i++) {
            int k = i;
            ts[i] = Thread.ofPlatform().start(() -> {
                try { go.await(); } catch (InterruptedException e) { return; }
                seen[k] = CONFIG.get();
            });
        }
        go.countDown();
        for (Thread t : ts) t.join();
        boolean same = true;
        for (Config c : seen) same &= c == seen[0];
        System.out.println("  스레드 8개가 동시에 CONFIG.get() → 읽은 횟수 " + CONFIG_LOADS.get() + ", 모두 같은 객체? " + same + " " + seen[0]);
        System.out.print("  StableValue.list(5): 만든 직후 계산 " + PAGE_LOADS.get() + "번");
        String p3 = PAGES.get(3);
        PAGES.get(3);
        System.out.println(" → get(3) 두 번 뒤 " + PAGE_LOADS.get() + "번(" + p3 + ") → 전체 출력 " + PAGES + " 뒤 " + PAGE_LOADS.get() + "번");
        StableValue<String> once = StableValue.of();
        boolean first = once.trySet("처음"), second = once.trySet("두번째");
        System.out.println("  StableValue.of(): trySet 두 번 → " + first + ", " + second + " | 값 " + once.orElseThrow());
        long best = Long.MAX_VALUE;
        Config last = null;
        for (int round = 0; round < 5; round++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 100_000_000; i++) last = CONFIG.get();
            best = Math.min(best, System.nanoTime() - t0);
        }
        System.out.printf("  CONFIG.get() 1억 번(5번 중 최솟값): 한 번당 %.2f ns%s%n", best / 1e8, last == null ? "?" : "");
    }
}
