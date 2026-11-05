import java.io.InputStream;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;
import java.util.zip.*;

/**
 * 14-01 java.util.concurrent 지도.
 *   java JucMap      → ①~④ 전부
 */
public class JucMap {
    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        inventory();
        authors();
        counting();
        waiting();
    }

    // ───────────── ① 패키지 안에 무엇이 있나 ─────────────
    static void inventory() throws Exception {
        System.out.println("① JDK 25의 java.util.concurrent 공개 타입 (jrt 파일 시스템에서 직접 세기)");
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        Map<String, List<String>> byPkg = new TreeMap<>();
        for (String pkg : List.of("java/util/concurrent", "java/util/concurrent/atomic", "java/util/concurrent/locks")) {
            Path dir = jrt.getPath("/modules/java.base", pkg);
            try (Stream<Path> s = Files.list(dir)) {
                for (Path p : s.toList()) {
                    String f = p.getFileName().toString();
                    if (!f.endsWith(".class") || f.contains("$")) continue;
                    String cn = pkg.replace('/', '.') + "." + f.substring(0, f.length() - 6);
                    Class<?> c = Class.forName(cn, false, ClassLoader.getSystemClassLoader());
                    if (!java.lang.reflect.Modifier.isPublic(c.getModifiers())) continue;
                    byPkg.computeIfAbsent(pkg.replace('/', '.'), k -> new ArrayList<>()).add(c.getSimpleName());
                }
            }
        }
        int total = 0;
        for (var e : byPkg.entrySet()) {
            total += e.getValue().size();
            System.out.printf("   %-30s %2d개%n", e.getKey(), e.getValue().size());
        }
        System.out.println("   합계 " + total + "개");
        // 분류
        List<String> all = byPkg.get("java.util.concurrent");
        Map<String, List<String>> cat = new LinkedHashMap<>();
        for (String n : all) {
            String k;
            if (n.contains("Executor") || n.contains("ThreadFactory") || n.equals("RejectedExecutionHandler") || n.startsWith("ForkJoin") || n.endsWith("Task") || n.equals("RecursiveAction") || n.equals("CountedCompleter") || n.equals("Executors")) k = "실행(Executor·풀·Fork/Join)";
            else if (n.contains("Future") || n.equals("Callable") || n.contains("CompletionStage") || n.contains("CompletionService")) k = "결과(Future·CompletableFuture)";
            else if (n.contains("Queue") || n.contains("Deque") || n.startsWith("Concurrent") || n.startsWith("CopyOnWrite")) k = "컬렉션·큐";
            else if (List.of("CountDownLatch", "CyclicBarrier", "Semaphore", "Phaser", "Exchanger").contains(n)) k = "동기화 도구";
            else if (n.endsWith("Exception")) k = "예외";
            else k = "기타";
            cat.computeIfAbsent(k, x -> new ArrayList<>()).add(n);
        }
        cat.forEach((k, v) -> System.out.printf("     %-28s %2d개: %s%n", k, v.size(), String.join(", ", v.stream().sorted().toList())));
    }

    // ───────────── ② 누가 만들었나 ─────────────
    static void authors() throws Exception {
        System.out.println("② src.zip의 java.util.concurrent 소스 파일에서 @author 세기");
        Path src = Path.of(System.getProperty("java.home"), "lib", "src.zip");
        if (!Files.exists(src)) { System.out.println("   (src.zip 없음)"); return; }
        Map<String, Integer> authors = new TreeMap<>();
        int files = 0, lea = 0;
        try (ZipFile z = new ZipFile(src.toFile())) {
            for (ZipEntry e : Collections.list(z.entries())) {
                String n = e.getName();
                if (!n.startsWith("java.base/java/util/concurrent/") || !n.endsWith(".java")) continue;
                files++;
                String text;
                try (InputStream in = z.getInputStream(e)) { text = new String(in.readAllBytes()); }
                boolean hasLea = false;
                for (String line : text.lines().toList()) {
                    int i = line.indexOf("@author");
                    if (i >= 0) { String who = line.substring(i + 7).trim(); authors.merge(who, 1, Integer::sum); if (who.contains("Doug Lea")) hasLea = true; }
                }
                if (hasLea) lea++;
            }
        }
        System.out.printf("   소스 파일 %d개 중 @author Doug Lea가 있는 파일 %d개%n", files, lea);
        authors.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                .forEach(e -> System.out.printf("     %-24s %3d번%n", e.getKey(), e.getValue()));
    }

    // ───────────── ③ 같은 일, 네 가지 도구: 세기 ─────────────
    static long sink;
    static void counting() throws Exception {
        System.out.println("③ 두 스레드가 각 1,000만 번 +1 — 같은 일을 네 가지 도구로 (3번 중 가장 빠른 값)");
        String[] names = { "synchronized", "ReentrantLock", "AtomicLong.incrementAndGet", "LongAdder.increment" };
        for (int m = 0; m < 4; m++) {
            long best = Long.MAX_VALUE, result = 0;
            for (int rep = 0; rep < 3; rep++) {
                Object mon = new Object(); long[] box = { 0 };
                ReentrantLock rl = new ReentrantLock();
                AtomicLong al = new AtomicLong(); LongAdder ad = new LongAdder();
                final int mode = m;
                Runnable r = () -> {
                    for (int i = 0; i < 10_000_000; i++) {
                        switch (mode) {
                            case 0 -> { synchronized (mon) { box[0]++; } }
                            case 1 -> { rl.lock(); try { box[0]++; } finally { rl.unlock(); } }
                            case 2 -> al.incrementAndGet();
                            default -> ad.increment();
                        }
                    }
                };
                Thread t1 = new Thread(r), t2 = new Thread(r);
                long t0 = System.nanoTime();
                t1.start(); t2.start(); t1.join(); t2.join();
                best = Math.min(best, System.nanoTime() - t0);
                result = switch (mode) { case 0, 1 -> box[0]; case 2 -> al.get(); default -> ad.sum(); };
            }
            System.out.printf("   %-28s %6.0f ms · 결과 %,d%n", names[m], best / 1e6, result);
        }
    }

    // ───────────── ④ 같은 일, 네 가지 도구: 기다리기 ─────────────
    /** 100 ms 걸리는 막히는 작업(예: 원격 호출)을 흉내 */
    static int work(int i) { try { Thread.sleep(100); } catch (InterruptedException e) { throw new RuntimeException(e); } return i * i; }

    static void waiting() throws Exception {
        System.out.println("④ 100 ms씩 막히는 작업 8개를 돌리고 모두 끝날 때까지 기다려 결과를 합치기 — 네 가지 도구");
        int expected = 0; for (int i = 0; i < 8; i++) expected += i * i;
        // 1. Thread + join
        long t0 = System.nanoTime();
        int[] res = new int[8]; Thread[] ts = new Thread[8];
        for (int i = 0; i < 8; i++) { final int k = i; ts[i] = new Thread(() -> res[k] = work(k)); ts[i].start(); }
        for (Thread t : ts) t.join();
        report("Thread 8개 + join()", Arrays.stream(res).sum(), expected, t0);
        // 2. CountDownLatch
        t0 = System.nanoTime();
        int[] res2 = new int[8]; CountDownLatch done = new CountDownLatch(8);
        for (int i = 0; i < 8; i++) { final int k = i; new Thread(() -> { res2[k] = work(k); done.countDown(); }).start(); }
        done.await();
        report("Thread 8개 + CountDownLatch", Arrays.stream(res2).sum(), expected, t0);
        // 3. ExecutorService.invokeAll
        t0 = System.nanoTime();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Callable<Integer>> tasks = IntStream.range(0, 8).<Callable<Integer>>mapToObj(k -> () -> work(k)).toList();
            int sum = 0; for (Future<Integer> f : pool.invokeAll(tasks)) sum += f.get();
            report("스레드 2개 풀 + invokeAll", sum, expected, t0);
        }
        // 4. CompletableFuture
        t0 = System.nanoTime();
        List<CompletableFuture<Integer>> cfs = IntStream.range(0, 8).mapToObj(k -> CompletableFuture.supplyAsync(() -> work(k))).toList();
        int sum4 = CompletableFuture.allOf(cfs.toArray(CompletableFuture[]::new)).thenApply(v -> cfs.stream().mapToInt(CompletableFuture::join).sum()).join();
        report("CompletableFuture.allOf (공용 풀)", sum4, expected, t0);
        System.out.println("   공용 풀(ForkJoinPool.commonPool) 병렬도: " + ForkJoinPool.commonPool().getParallelism());
    }
    static void report(String name, int got, int expected, long t0) {
        System.out.printf("   %-34s %5.0f ms · 합 %d %s%n", name, (System.nanoTime() - t0) / 1e6, got, got == expected ? "(맞음)" : "(틀림!)");
    }
}
