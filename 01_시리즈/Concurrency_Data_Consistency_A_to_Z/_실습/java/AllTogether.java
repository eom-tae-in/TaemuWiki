import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 셋을 함께 부르고 하나가 실패하면, 나머지는 어떻게 될까요? */
public class AllTogether {
    static final Set<String> finished = ConcurrentHashMap.newKeySet();
    static String call(String name, long ms, boolean fail) throws InterruptedException {
        Thread.sleep(ms);
        if (fail) throw new IllegalStateException(name + " 실패");
        finished.add(name);
        return name;
    }
    static <T> CompletableFuture<T> async(Callable<T> c, Executor pool) {
        return CompletableFuture.supplyAsync(() -> { try { return c.call(); } catch (Exception e) { throw new CompletionException(e); } }, pool);
    }

    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(6)) {
            // #region allof
            var user = async(() -> call("회원", 100, false), pool);
            var bike = async(() -> call("자전거", 50, true), pool);
            var fee = async(() -> call("요금", 400, false), pool);
            long t = System.nanoTime();
            try { CompletableFuture.allOf(user, bike, fee).join(); }
            catch (CompletionException e) { report("allOf", t, e.getCause()); }
            // #endregion

            finished.clear();
            // #region failfast
            var jobs = new ExecutorCompletionService<String>(pool);
            var all = List.of(jobs.submit(() -> call("회원", 100, false)),
                              jobs.submit(() -> call("자전거", 50, true)),
                              jobs.submit(() -> call("요금", 400, false)));
            t = System.nanoTime();
            try { for (int i = 0; i < 3; i++) jobs.take().get(); }       // 끝난 순서대로 꺼내요
            catch (ExecutionException e) {
                report("끝난 순서대로", t, e.getCause());
                all.forEach(f -> f.cancel(true));                        // 나머지도 멈춰요
            }
            // #endregion
            Thread.sleep(500);
            System.out.println("0.5초 뒤에 끝까지 한 일: " + finished);
        }
    }
    static void report(String how, long since, Throwable e) {
        System.out.printf("%s: 약 %d0ms 뒤에 '%s'를 앎, 그때까지 끝난 일 %s%n", how, Math.round((System.nanoTime() - since) / 1e7), e.getMessage(), new TreeSet<>(finished));
    }
}
