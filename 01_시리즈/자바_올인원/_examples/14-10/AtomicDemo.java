import java.lang.invoke.*;
import java.lang.management.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/**
 * 14-10 원자적 연산과 CAS.
 *   java --add-opens java.base/java.util.concurrent.atomic=ALL-UNNAMED AtomicDemo
 *   (③의 LongAdder 칸 수를 리플렉션으로 엿보려고 --add-opens를 붙여요)
 */
public class AtomicDemo {
    public static void main(String[] a) throws Exception {
        if (a.length == 2 && a[0].equals("mem")) { System.out.println(memChild(Integer.parseInt(a[1]))); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        lostUpdates();
        casRetries();
        counters();
        aba();
        varHandles();
        sideEffects();
    }

    static void run(int n, IntConsumer body) throws InterruptedException {
        Thread[] ts = new Thread[n];
        for (int i = 0; i < n; i++) { final int id = i; ts[i] = new Thread(() -> body.accept(id)); }
        for (Thread t : ts) t.start();
        for (Thread t : ts) t.join();
    }

    // ───────────── ① 잃어버린 증가 ─────────────
    static int plain;
    static volatile int vol;
    static void lostUpdates() throws Exception {
        System.out.println("① 스레드 2개 × 1,000만 번 증가 — 기대값 20,000,000");
        AtomicInteger at = new AtomicInteger();
        for (int k = 0; k < 3; k++) {
            plain = 0; vol = 0; at.set(0);
            final int kind = k;
            long t0 = System.nanoTime();
            run(2, id -> { for (int i = 0; i < 10_000_000; i++) { if (kind == 0) plain++; else if (kind == 1) vol++; else at.incrementAndGet(); } });
            long ms = (System.nanoTime() - t0) / 1_000_000;
            int r = kind == 0 ? plain : kind == 1 ? vol : at.get();
            System.out.printf("   %-28s 결과 %,11d · 잃어버린 증가 %,10d · %,d ms%n",
                    kind == 0 ? "int ++" : kind == 1 ? "volatile int ++" : "AtomicInteger.incrementAndGet", r, 20_000_000 - r, ms);
        }
    }

    // ───────────── ② CAS 재시도 ─────────────
    static void casRetries() throws Exception {
        System.out.println("② CAS 루프로 직접 증가 — 스레드 수별 실패(재시도) 횟수와 1회당 시간 (스레드마다 200만 번)");
        for (int warm = 0; warm < 2; warm++) for (int n : new int[] { 1, 2, 4, 8 }) {
            AtomicLong v = new AtomicLong();
            LongAdder fails = new LongAdder();
            long t0 = System.nanoTime();
            run(n, id -> {
                long f = 0;
                for (int i = 0; i < 2_000_000; i++) {
                    long cur;
                    do { cur = v.get(); } while (!v.compareAndSet(cur, cur + 1) && ++f > 0);
                }
                fails.add(f);
            });
            long ns = System.nanoTime() - t0;
            if (warm == 1)
                System.out.printf("   스레드 %d개: 결과 %,11d · 실패 %,11d번 (성공 1번당 %.2f번) · 증가 1번당 %.1f ns%n",
                        n, v.get(), fails.sum(), fails.sum() / (double) v.get(), ns / (double) v.get());
        }
        System.out.println("   같은 일을 getAndIncrement로 (x86에서는 lock xadd 한 번 — 실패가 없음):");
        for (int n : new int[] { 1, 2, 8 }) {
            AtomicLong v = new AtomicLong();
            long t0 = System.nanoTime();
            run(n, id -> { for (int i = 0; i < 2_000_000; i++) v.getAndIncrement(); });
            System.out.printf("   스레드 %d개: 증가 1번당 %.1f ns%n", n, (System.nanoTime() - t0) / (double) v.get());
        }
    }

    // ───────────── ③ AtomicLong vs LongAdder ─────────────
    static void counters() throws Exception {
        System.out.println("③ 카운터 — 스레드마다 500만 번 증가, 3번 중 가장 빠른 값(ms)");
        System.out.println("   스레드 | synchronized | AtomicLong | LongAdder");
        for (int warm = 0; warm < 2; warm++) for (int n : new int[] { 1, 2, 4, 8 }) {
            long[] best = { Long.MAX_VALUE, Long.MAX_VALUE, Long.MAX_VALUE };
            for (int rep = 0; rep < 3; rep++) for (int kind = 0; kind < 3; kind++) {
                Object lock = new Object(); long[] box = new long[1];
                AtomicLong al = new AtomicLong(); LongAdder la = new LongAdder();
                final int k = kind;
                long t0 = System.nanoTime();
                run(n, id -> {
                    for (int i = 0; i < 5_000_000; i++) {
                        if (k == 0) synchronized (lock) { box[0]++; }
                        else if (k == 1) al.incrementAndGet();
                        else la.increment();
                    }
                });
                best[kind] = Math.min(best[kind], System.nanoTime() - t0);
                long r = k == 0 ? box[0] : k == 1 ? al.get() : la.sum();
                if (r != 5_000_000L * n) throw new AssertionError(r);
            }
            if (warm == 1) System.out.printf("   %6d | %,12d | %,10d | %,9d%n", n, best[0] / 1_000_000, best[1] / 1_000_000, best[2] / 1_000_000);
        }
        LongAdder la = new LongAdder();
        run(8, id -> { for (int i = 0; i < 1_000_000; i++) la.increment(); });
        Field f = Class.forName("java.util.concurrent.atomic.Striped64").getDeclaredField("cells");
        f.setAccessible(true);
        Object[] cells = (Object[]) f.get(la);
        long used = cells == null ? 0 : Arrays.stream(cells).filter(Objects::nonNull).count();
        System.out.println("   스레드 8개가 다툰 뒤 LongAdder의 칸(cells): " + (cells == null ? "없음" : cells.length + "칸 중 " + used + "칸 사용") + " — 코어 수(" + Runtime.getRuntime().availableProcessors() + ")에서 멈춤");
        LongAdder quiet = new LongAdder();
        for (int i = 0; i < 1_000_000; i++) quiet.increment();
        System.out.println("   한 스레드만 쓴 LongAdder의 칸: " + (f.get(quiet) == null ? "없음 (base 하나로 충분 — 다툼이 없으면 칸을 안 만듦)" : "있음"));

        // 읽기 비용
        AtomicLong al = new AtomicLong(42);
        long sink = 0, t0 = System.nanoTime();
        for (int i = 0; i < 50_000_000; i++) sink += al.get();
        long t1 = System.nanoTime();
        for (int i = 0; i < 50_000_000; i++) sink += la.sum();
        long t2 = System.nanoTime();
        System.out.printf("   읽기 1번: AtomicLong.get() %.2f ns · LongAdder.sum() %.2f ns (칸을 다 더함) [%d]%n", (t1 - t0) / 5e7, (t2 - t1) / 5e7, sink & 1);
    }

    // ───────────── ④ ABA ─────────────
    static final class Node { final String name; Node next; Node(String n) { name = n; } public String toString() { return name; } }
    static String list(Node n) { StringJoiner j = new StringJoiner(", ", "[", "]"); for (int g = 0; n != null && g < 10; n = n.next, g++) j.add(n.name); return j.toString(); }

    static void aba() throws Exception {
        System.out.println("④ ABA — 스택 [A, B, C]에서 T1이 pop하려고 top=A, next=B를 읽고 멈춘 사이 T2가 pop A, pop B, push A");
        for (int mode = 0; mode < 3; mode++) {
            Node A = new Node("A"), B = new Node("B"), C = new Node("C");
            A.next = B; B.next = C;
            AtomicReference<Node> top = new AtomicReference<>(A);
            AtomicStampedReference<Node> stamped = new AtomicStampedReference<>(A, 0);
            CountDownLatch t1Read = new CountDownLatch(1), t2Done = new CountDownLatch(1);
            final int m = mode;
            String[] t1Result = new String[1];
            Thread t1 = new Thread(() -> {
                try {
                    if (m == 2) {
                        int[] st = new int[1];
                        Node old = stamped.get(st);
                        Node next = old.next;
                        t1Read.countDown(); t2Done.await();
                        boolean ok = stamped.compareAndSet(old, next, st[0], st[0] + 1);
                        t1Result[0] = "CAS(A→B, 도장 " + st[0] + "→" + (st[0] + 1) + ") " + ok;
                        if (!ok) {          // 다시 읽고 재시도
                            old = stamped.get(st); next = old.next;
                            ok = stamped.compareAndSet(old, next, st[0], st[0] + 1);
                            t1Result[0] += " → 다시 읽어 pop " + old + " " + ok;
                        }
                    } else {
                        Node old = top.get();
                        Node next = old.next;
                        t1Read.countDown(); t2Done.await();
                        boolean ok = top.compareAndSet(old, next);
                        t1Result[0] = "CAS(top: " + old + " → " + next + ") " + ok;
                        if (!ok) { old = top.get(); ok = top.compareAndSet(old, old.next); t1Result[0] += " → 다시 읽어 pop " + old + " " + ok; }
                    }
                } catch (InterruptedException e) { }
            });
            t1.start(); t1Read.await();
            // T2: pop A, pop B, push (A를 재사용 / 새 노드)
            Node pushed;
            if (mode == 2) {
                int[] st = new int[1];
                Node x = stamped.get(st); stamped.compareAndSet(x, x.next, st[0], st[0] + 1);       // pop A
                x = stamped.get(st); stamped.compareAndSet(x, x.next, st[0], st[0] + 1);           // pop B
                A.next = stamped.getReference(); pushed = A;
                stamped.compareAndSet(stamped.getReference(), A, st[0] + 1, st[0] + 2);            // push A (재사용)
            } else {
                Node x = top.get(); top.compareAndSet(x, x.next);      // pop A
                x = top.get(); top.compareAndSet(x, x.next);           // pop B — T2가 B를 가져가 씀
                pushed = mode == 0 ? A : new Node("A'");               // 0: 노드 재사용(풀), 1: 새 노드
                pushed.next = top.get();
                top.compareAndSet(pushed.next, pushed);
            }
            String afterT2 = list(mode == 2 ? stamped.getReference() : top.get());
            t2Done.countDown(); t1.join();
            String fin = list(mode == 2 ? stamped.getReference() : top.get());
            System.out.printf("   %-40s T2 뒤 %s · T1 %s · 최종 %s%s%n",
                    mode == 0 ? "AtomicReference + 노드 재사용(풀)" : mode == 1 ? "AtomicReference + 매번 새 노드" : "AtomicStampedReference + 노드 재사용",
                    afterT2, t1Result[0], fin, mode == 0 ? "  ← T2가 가져간 B가 되살아남!" : "");
        }
        System.out.println("   값의 ABA: 잔액 100 → 50 → 100 사이에 CAS(100 → 90)는? " + valueAba());
    }
    static boolean valueAba() {
        AtomicInteger bal = new AtomicInteger(100);
        int seen = bal.get();
        bal.addAndGet(-50); bal.addAndGet(50);     // 다른 스레드가 출금 후 입금했다고 치면
        return bal.compareAndSet(seen, 90);         // 값만 같으니 성공 — 그 사이 일은 모름
    }

    // ───────────── ⑤ VarHandle과 필드 업데이터 ─────────────
    static final class WithAtomic { final AtomicInteger hits = new AtomicInteger(); }
    static final class WithVolatile {
        volatile int hits;
        static final VarHandle HITS;
        static { try { HITS = MethodHandles.lookup().findVarHandle(WithVolatile.class, "hits", int.class); } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); } }
    }
    static final AtomicIntegerFieldUpdater<WithVolatile> UPD = AtomicIntegerFieldUpdater.newUpdater(WithVolatile.class, "hits");

    static long memViaChild(int kind) throws Exception {
        String jbin = java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString();
        Process p = new ProcessBuilder(jbin, "-XX:+UseSerialGC", "-Xmx512m", "-cp", System.getProperty("java.class.path"), "AtomicDemo", "mem", String.valueOf(kind)).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).findFirst().orElse("0");
        p.waitFor();
        return Long.parseLong(out.trim());
    }
    static long memChild(int kind) {
        int N = 1_000_000;
        long base = usedHeap();
        Object[] keep = new Object[N];
        for (int i = 0; i < N; i++) keep[i] = kind == 0 ? new WithAtomic() : new WithVolatile();
        long used = usedHeap() - base;
        if (keep[N - 1] == null) throw new AssertionError();
        return used;
    }
    static long usedHeap() { for (int i = 0; i < 3; i++) System.gc(); return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }

    static void varHandles() throws Exception {
        System.out.println("⑤ VarHandle — 감싸는 객체 없이 필드·배열 칸에 원자적 연산");
        System.out.println("   접근 모드 수: " + VarHandle.AccessMode.values().length + "가지 (읽기·쓰기 8 · CAS 계열 8 · getAndSet/Add/BitwiseOr·And·Xor 각 3 = 15)");
        WithVolatile w = new WithVolatile();
        int witness1 = (int) WithVolatile.HITS.compareAndExchange(w, 0, 10);
        int witness2 = (int) WithVolatile.HITS.compareAndExchange(w, 0, 20);
        System.out.println("   compareAndExchange(0→10) 돌려준 값 " + witness1 + " · 다시 (0→20) 돌려준 값 " + witness2 + " → 실패하면 '실제로 있던 값'을 알려 줌 · hits=" + w.hits);

        int[] arr = new int[4];
        VarHandle AH = MethodHandles.arrayElementVarHandle(int[].class);
        run(2, id -> { for (int i = 0; i < 5_000_000; i++) AH.getAndAdd(arr, 2, 1); });
        System.out.println("   int[] 칸 하나를 두 스레드가 VarHandle.getAndAdd로 500만 번씩 → " + String.format("%,d", arr[2]) + " (그냥 int[]인데도 정확)");

        // 메모리: 객체 100만 개 — 새 JVM(SerialGC)에서 재야 숫자가 안정돼요
        long m1 = memViaChild(0), m2 = memViaChild(1);
        System.out.printf("   객체 100만 개(배열 포함): AtomicInteger 필드 %.1f MiB · volatile int + VarHandle %.1f MiB → 객체 하나당 %d바이트 차이%n",
                m1 / 1048576.0, m2 / 1048576.0, (m1 - m2) / 1_000_000);

        // 속도: 한 스레드, 1억 번
        WithAtomic wa = new WithAtomic(); WithVolatile wv = new WithVolatile();
        for (int warm = 0; warm < 2; warm++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < 100_000_000; i++) wa.hits.incrementAndGet();
            long t1 = System.nanoTime();
            for (int i = 0; i < 100_000_000; i++) WithVolatile.HITS.getAndAdd(wv, 1);
            long t2 = System.nanoTime();
            for (int i = 0; i < 100_000_000; i++) UPD.incrementAndGet(wv);
            long t3 = System.nanoTime();
            if (warm == 1) System.out.printf("   한 스레드 1억 번 증가 1번당: AtomicInteger %.2f ns · VarHandle %.2f ns · FieldUpdater %.2f ns%n",
                    (t1 - t0) / 1e8, (t2 - t1) / 1e8, (t3 - t2) / 1e8);
        }
        // 약한 CAS
        AtomicInteger weak = new AtomicInteger();
        long spurious = 0;
        for (int i = 0; i < 50_000_000; i++) { int v = weak.get(); if (!weak.weakCompareAndSetPlain(v, v + 1)) spurious++; }
        System.out.printf("   경쟁 없이 weakCompareAndSetPlain 5,000만 번 → 가짜 실패 %d번 (x86은 강한 cmpxchg와 같은 명령)%n", spurious);
    }

    // ───────────── ⑥ updateAndGet의 함수는 여러 번 불려요 ─────────────
    static void sideEffects() throws Exception {
        System.out.println("⑥ updateAndGet(f) — 스레드 4개 × 50만 번, f가 불린 횟수");
        AtomicLong v = new AtomicLong();
        LongAdder calls = new LongAdder();
        run(4, id -> { for (int i = 0; i < 500_000; i++) v.updateAndGet(x -> { calls.increment(); return x + 1; }); });
        System.out.printf("   성공 %,d번 · f 호출 %,d번 (%.2f배) → f는 부작용 없이, 다시 불려도 되게%n", v.get(), calls.sum(), calls.sum() / (double) v.get());
    }
}
