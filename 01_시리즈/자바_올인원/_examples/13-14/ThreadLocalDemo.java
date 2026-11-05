import java.lang.management.ManagementFactory;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 13-14 ThreadLocal.
 *   java --add-opens java.base/java.lang=ALL-UNNAMED ThreadLocalDemo      → ①~⑦ 전부
 *   (② 내부 구조는 리플렉션으로 Thread.threadLocals를 들여다봐서 --add-opens가 필요)
 */
public class ThreadLocalDemo {
    public static void main(String[] a) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(a));
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개, 최대 힙 " + Runtime.getRuntime().maxMemory() / (1 << 20) + " MiB");
        if (only.isEmpty() || only.contains("1")) basics();
        if (only.isEmpty() || only.contains("2")) internals();
        if (only.isEmpty() || only.contains("3")) infoLeak();
        if (only.isEmpty() || only.contains("4")) memoryLeak();
        if (only.isEmpty() || only.contains("5")) inheritable();
        if (only.isEmpty() || only.contains("6")) cost();
        if (only.isEmpty() || only.contains("7")) virtualThreads();
    }

    static long usedAfterGc() {
        for (int i = 0; i < 3; i++) System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }
    static String mib(long b) { return String.format("%.1f MiB", b / 1048576.0); }

    // ───────────── ① 기본 ─────────────
    static final ThreadLocal<StringBuilder> BUF = ThreadLocal.withInitial(StringBuilder::new);

    static void basics() throws Exception {
        System.out.println("① 같은 ThreadLocal 변수, 스레드마다 다른 값");
        Runnable r = () -> {
            StringBuilder sb = BUF.get();
            for (int i = 0; i < 3; i++) sb.append(Thread.currentThread().getName().charAt(0));
            System.out.printf("   %s: BUF.get() = \"%s\" (객체 #%08x)%n", Thread.currentThread().getName(), sb, System.identityHashCode(sb));
        };
        Thread x = new Thread(r, "X-스레드"), y = new Thread(r, "Y-스레드");
        x.start(); x.join(); y.start(); y.join();
        r.run();
    }

    // ───────────── ② 내부 구조 ─────────────
    static void internals() throws Exception {
        System.out.println("② Thread.threadLocals(ThreadLocalMap)를 리플렉션으로 들여다보기 — 새 스레드에서");
        Field hashF = ThreadLocal.class.getDeclaredField("threadLocalHashCode"); hashF.setAccessible(true);
        Thread t = new Thread(() -> {
            try {
                ThreadLocal<?>[] tls = new ThreadLocal<?>[3];
                for (int i = 0; i < 3; i++) tls[i] = new ThreadLocal<>();
                int h0 = hashF.getInt(tls[0]), h1 = hashF.getInt(tls[1]), h2 = hashF.getInt(tls[2]);
                System.out.printf("   연달아 만든 ThreadLocal 3개의 해시 차이: 0x%08x, 0x%08x (HASH_INCREMENT = 0x61c88647)%n", h1 - h0, h2 - h1);
                System.out.print("   16칸 표에 8개를 넣을 때의 칸 번호(해시 & 15): ");
                ThreadLocal<?>[] more = new ThreadLocal<?>[8];
                for (int i = 0; i < 8; i++) { more[i] = new ThreadLocal<>(); System.out.print((hashF.getInt(more[i]) & 15) + " "); }
                System.out.println();

                ThreadLocal<byte[]> big = new ThreadLocal<>();
                big.set(new byte[32 << 20]);                 // 32 MiB
                System.out.printf("   32 MiB를 set한 뒤: 표 %s%n", describe());
                long before = usedAfterGc();
                WeakReference<ThreadLocal<byte[]>> probe = new WeakReference<>(big);
                big = null;                                   // ThreadLocal 객체를 더는 참조하지 않음
                long after = usedAfterGc();
                System.out.printf("   ThreadLocal 참조를 버리고 GC: 키 수거됨? %s · 표 %s · 힙 %s → %s%n",
                        probe.get() == null, describe(), mib(before), mib(after));
                ThreadLocal<String> other = new ThreadLocal<>();
                other.set("x"); other.get();
                System.out.printf("   다른 ThreadLocal로 set·get 한 번 뒤: 표 %s · 힙 %s%n", describe(), mib(usedAfterGc()));
                for (int i = 0; i < 20; i++) { ThreadLocal<Integer> z = new ThreadLocal<>(); z.set(i); }
                System.out.printf("   새 ThreadLocal 20개를 더 set한 뒤:   표 %s · 힙 %s%n", describe(), mib(usedAfterGc()));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        t.start(); t.join();
    }

    static String describe() throws Exception {
        Field mapF = Thread.class.getDeclaredField("threadLocals"); mapF.setAccessible(true);
        Object map = mapF.get(Thread.currentThread());
        Field tableF = map.getClass().getDeclaredField("table"); tableF.setAccessible(true);
        Object[] table = (Object[]) tableF.get(map);
        int live = 0, stale = 0; long staleBytes = 0;
        for (Object e : table) {
            if (e == null) continue;
            Field vf = e.getClass().getDeclaredField("value"); vf.setAccessible(true);
            Object v = vf.get(e);
            if (((WeakReference<?>) e).get() == null) { stale++; if (v instanceof byte[] b) staleBytes += b.length; }
            else live++;
        }
        return String.format("길이 %d, 살아 있는 항목 %d, 키 없는 항목 %d%s", table.length, live, stale, staleBytes > 0 ? " (값 " + mib(staleBytes) + " 남음)" : "");
    }

    // ───────────── ③ 정보 누수 ─────────────
    static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    static void infoLeak() throws Exception {
        System.out.println("③ 스레드 2개짜리 풀에서 '로그인 요청'(CURRENT_USER 설정)과 '익명 요청'(설정 안 함) 1,000개씩 번갈아");
        for (boolean cleanup : new boolean[] { false, true }) {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            AtomicInteger leaked = new AtomicInteger();
            Set<String> seen = ConcurrentHashMap.newKeySet();
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < 2000; i++) {
                final int n = i;
                fs.add(pool.submit(() -> {
                    try {
                        if (n % 2 == 0) CURRENT_USER.set("user-" + n);         // 로그인 요청
                        else {                                                  // 익명 요청: 아무도 아니어야 함
                            String u = CURRENT_USER.get();
                            if (u != null) { leaked.incrementAndGet(); if (seen.size() < 3) seen.add(u); }
                        }
                    } finally {
                        if (cleanup) CURRENT_USER.remove();
                    }
                }));
            }
            for (Future<?> f : fs) f.get();
            pool.shutdown();
            System.out.printf("   %-24s 익명 요청 1,000개 중 다른 사용자로 보인 요청 %,d개 %s%n",
                    cleanup ? "finally에서 remove()" : "remove() 없음", leaked.get(), seen.isEmpty() ? "" : "(예: " + seen + ")");
        }
    }

    // ───────────── ④ 메모리 누수 ─────────────
    static final ThreadLocal<byte[]> CACHE = new ThreadLocal<>();

    static void memoryLeak() throws Exception {
        System.out.println("④ 스레드 4개짜리 풀에서 작업 40개가 각자 16 MiB를 static ThreadLocal에 넣음 — 작업이 다 끝난 뒤 힙");
        for (boolean cleanup : new boolean[] { false, true }) {
            long base = usedAfterGc();
            ExecutorService pool = Executors.newFixedThreadPool(4);
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < 40; i++) fs.add(pool.submit(() -> {
                try { CACHE.set(new byte[16 << 20]); CACHE.get()[0] = 1; }
                finally { if (cleanup) CACHE.remove(); }
            }));
            for (Future<?> f : fs) f.get();
            long held = usedAfterGc() - base;
            pool.shutdown(); pool.awaitTermination(5, TimeUnit.SECONDS);
            long afterShutdown = usedAfterGc() - base;
            System.out.printf("   %-24s 작업 끝난 뒤 남은 힙 %s · 풀 종료 후 %s%n", cleanup ? "finally에서 remove()" : "remove() 없음", mib(held), mib(afterShutdown));
        }
    }

    // ───────────── ⑤ InheritableThreadLocal과 풀 ─────────────
    static final InheritableThreadLocal<String> REQUEST_ID = new InheritableThreadLocal<>();

    static void inheritable() throws Exception {
        System.out.println("⑤ InheritableThreadLocal — main이 요청 id를 바꿔 가며 같은 풀에 작업을 넘김");
        ExecutorService pool = Executors.newFixedThreadPool(1);
        for (String id : List.of("req-1", "req-2", "req-3")) {
            REQUEST_ID.set(id);
            String inPool = pool.submit(REQUEST_ID::get).get();
            String inNew;
            Thread t = new Thread(() -> { }); t.start(); t.join();
            String[] box = new String[1];
            Thread t2 = new Thread(() -> box[0] = REQUEST_ID.get()); t2.start(); t2.join(); inNew = box[0];
            System.out.printf("   main = %s → 풀의 작업이 본 값 %s · 새 스레드가 본 값 %s%n", id, inPool, inNew);
        }
        pool.shutdown();
    }

    // ───────────── ⑥ 비용 ─────────────
    static final ThreadLocal<int[]> TL = ThreadLocal.withInitial(() -> new int[] { 1 });
    static final ScopedValue<int[]> SV = ScopedValue.newInstance();
    static int[] FIELD = { 1 };
    static long sink;

    static void cost() throws Exception {
        System.out.println("⑥ 값 1억 번 읽기 (5번 중 가장 빠른 값)");
        String[] names = { "static 필드", "ThreadLocal.get()", "ScopedValue.get()" };
        for (int m = 0; m < 3; m++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 5; rep++) {
                final int mode = m;
                long[] t = new long[1];
                Runnable body = () -> {
                    long t0 = System.nanoTime(); long s = 0;
                    switch (mode) {
                        case 0 -> { for (int i = 0; i < 100_000_000; i++) s += FIELD[0]; }
                        case 1 -> { for (int i = 0; i < 100_000_000; i++) s += TL.get()[0]; }
                        default -> { for (int i = 0; i < 100_000_000; i++) s += SV.get()[0]; }
                    }
                    sink += s; t[0] = System.nanoTime() - t0;
                };
                if (m == 2) ScopedValue.where(SV, new int[] { 1 }).run(body); else body.run();
                best = Math.min(best, t[0]);
            }
            System.out.printf("   %-20s %7.1f ms (%.2f ns/번)%n", names[m], best / 1e6, best / 1e8);
        }
    }

    // ───────────── ⑦ 가상 스레드 ─────────────
    static final ThreadLocal<byte[]> SCRATCH = ThreadLocal.withInitial(() -> new byte[16 << 10]);   // 스레드마다 16 KiB 작업 버퍼

    static void virtualThreads() throws Exception {
        System.out.println("⑦ 가상 스레드 10,000개가 동시에 살아 있는 동안 — 스레드마다 16 KiB 버퍼를 ThreadLocal에 캐시");
        for (boolean useTl : new boolean[] { true, false }) {
            long base = usedAfterGc();
            CountDownLatch ready = new CountDownLatch(10_000), release = new CountDownLatch(1);
            List<Thread> ts = new ArrayList<>();
            for (int i = 0; i < 10_000; i++) {
                ts.add(Thread.ofVirtual().start(() -> {
                    if (useTl) SCRATCH.get()[0] = 1;                 // 캐시: 스레드가 사는 동안 남음
                    else { byte[] b = new byte[16 << 10]; b[0] = 1; }  // 쓰고 버림
                    ready.countDown();
                    try { release.await(); } catch (InterruptedException e) { }
                }));
            }
            ready.await();
            long during = usedAfterGc() - base;
            release.countDown();
            for (Thread t : ts) t.join();
            System.out.printf("   %-32s 모두 살아 있을 때 힙 증가 %s%n", useTl ? "ThreadLocal 버퍼 캐시" : "쓸 때 만들고 버리기", mib(during));
        }
    }
}
