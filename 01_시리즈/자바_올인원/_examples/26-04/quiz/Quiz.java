import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 26-04 퀴즈 2: 출력 예측 — 가상 스레드의 성질 · 실행기 · ScopedValue. */
public class Quiz {
    static final ScopedValue<String> USER = ScopedValue.newInstance();

    public static void main(String[] args) throws Exception {
        Thread v = Thread.ofVirtual().name("v").unstarted(() -> { });
        v.setPriority(Thread.MAX_PRIORITY);
        String daemon;
        try {
            v.setDaemon(false);
            daemon = "ok";
        } catch (IllegalArgumentException e) {
            daemon = "IAE";
        }
        System.out.println(v.isVirtual() + " " + v.isDaemon() + " " + v.getPriority() + " " + daemon);

        Set<Thread> virt = ConcurrentHashMap.newKeySet();
        Set<Thread> plat = ConcurrentHashMap.newKeySet();
        try (ExecutorService ex = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < 10_000; i++) ex.submit(() -> virt.add(Thread.currentThread()));
        }
        try (ExecutorService ex = Executors.newFixedThreadPool(4)) {
            for (int i = 0; i < 10_000; i++) ex.submit(() -> plat.add(Thread.currentThread()));
        }
        System.out.println(virt.size() + " " + plat.size());

        String inside = ScopedValue.where(USER, "kim").call(() -> USER.get() + ":" + ScopedValue.where(USER, "lee").call(USER::get));
        System.out.println(inside + " " + USER.isBound());
    }
}
