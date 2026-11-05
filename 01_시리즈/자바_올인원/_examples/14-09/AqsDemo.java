import java.lang.reflect.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;
import java.util.stream.*;

/**
 * 14-09 AQS — 상태 하나와 대기 줄.
 *   java --add-opens java.base/java.util.concurrent=ALL-UNNAMED \
 *        --add-opens java.base/java.util.concurrent.locks=ALL-UNNAMED AqsDemo
 *   (②③은 JDK 내부 필드를 리플렉션으로 엿보므로 --add-opens가 필요해요)
 */
public class AqsDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] a) throws Exception {
        if (a.length == 2 && a[0].equals("child-count")) { System.out.println(countOnce(Integer.parseInt(a[1]))); return; }
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        whoUsesAqs();
        oneState();
        peekQueue();
        homemade();
        sharedChain();
        conditionQueues();
        lockSupport();
    }

    // ── 리플렉션 도우미 ─────────────────────────────────────────
    static Field field(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass())
            try { Field f = k.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException e) { }
        throw new IllegalArgumentException(name);
    }
    static Object get(Object o, String name) { try { return field(o.getClass(), name).get(o); } catch (IllegalAccessException e) { throw new RuntimeException(e); } }
    static Object sync(Object lockLike) { return get(lockLike, "sync"); }
    static long state(Object aqs) { return ((Number) get(aqs, "state")).longValue(); }

    static String node(Object n) {
        Thread w = (Thread) get(n, "waiter");
        int st = (int) get(n, "status");
        String s = st == 0 ? "0" : st == 1 ? "1(WAITING)" : st == 3 ? "3(COND|WAITING)" : st < 0 ? "음수(CANCELLED)" : String.valueOf(st);
        return n.getClass().getSimpleName() + "[waiter=" + (w == null ? "null" : w.getName()) + ", status=" + s + "]";
    }
    static String queue(Object aqs) {
        Object h = get(aqs, "head");
        if (h == null) return "head=null (아직 아무도 기다린 적 없음 — 줄은 처음 기다릴 때 만들어져요)";
        StringBuilder sb = new StringBuilder("head ");
        for (Object n = h; n != null; n = get(n, "next")) sb.append(n == h ? "" : " → ").append(node(n));
        return sb.toString();
    }

    // ───────────── ① 누가 AQS 위에 있나 ─────────────
    static void whoUsesAqs() throws Exception {
        System.out.println("① java.base에서 AbstractQueued(Long)Synchronizer를 상속한 클래스");
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        List<String> found = new ArrayList<>();
        try (Stream<Path> s = Files.walk(jrt.getPath("/modules/java.base"))) {
            for (Path p : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) {
                String n = p.toString().substring("/modules/java.base/".length()).replace('/', '.').replace(".class", "");
                if (n.equals("module-info")) continue;
                Class<?> c;
                try { c = Class.forName(n, false, null); } catch (Throwable t) { continue; }
                Class<?> sup = c.getSuperclass();
                if (sup == AbstractQueuedSynchronizer.class || sup == AbstractQueuedLongSynchronizer.class)
                    found.add(n.replace("java.util.concurrent.", "") + "  ← " + sup.getSimpleName());
            }
        }
        Collections.sort(found);
        found.forEach(x -> System.out.println("   " + x));
        System.out.println("   → 상속한 클래스 " + found.size() + "개 (공정/비공정 하위 클래스 포함)");
        System.out.println("   AQS를 쓰지 않는 것: CyclicBarrier의 필드 = " +
                Arrays.stream(CyclicBarrier.class.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers()))
                        .map(f -> f.getType().getSimpleName()).distinct().collect(Collectors.joining(", ")));
    }

    // ───────────── ② state 하나가 뜻하는 것 ─────────────
    static void oneState() throws Exception {
        System.out.println("② 도구마다 state(정수 하나)를 다르게 해석해요");
        ReentrantLock rl = new ReentrantLock();
        String s1 = "처음 " + state(sync(rl));
        rl.lock(); String s2 = " → lock() " + state(sync(rl));
        rl.lock(); String s3 = " → 또 lock() " + state(sync(rl));
        rl.unlock(); rl.unlock();
        System.out.println("   ReentrantLock      state = 재진입 횟수     : " + s1 + s2 + s3);

        Semaphore sem = new Semaphore(3);
        String t1 = "처음 " + state(sync(sem));
        sem.acquire(2);
        System.out.println("   Semaphore(3)       state = 남은 허가 수    : " + t1 + " → acquire(2) " + state(sync(sem)));

        CountDownLatch cdl = new CountDownLatch(3);
        String u1 = "처음 " + state(sync(cdl));
        cdl.countDown();
        System.out.println("   CountDownLatch(3)  state = 남은 카운트     : " + u1 + " → countDown() " + state(sync(cdl)));

        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        rw.readLock().lock(); rw.readLock().lock();
        long r2 = state(sync(rw));
        rw.readLock().unlock(); rw.readLock().unlock();
        rw.writeLock().lock(); rw.writeLock().lock();
        long w2 = state(sync(rw));
        rw.writeLock().unlock(); rw.writeLock().unlock();
        System.out.printf("   ReentrantReadWriteLock state(long) = 위 32비트 읽기 · 아래 32비트 쓰기 : 읽기 2번 %,d (0x%x) · 쓰기 2번 %d%n", r2, r2, w2);

        ThreadPoolExecutor tpe = new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
        CountDownLatch go = new CountDownLatch(1);
        tpe.prestartCoreThread();
        tpe.execute(() -> { try { go.await(); } catch (InterruptedException e) { } });
        sleep(100);
        @SuppressWarnings("unchecked")
        HashSet<Object> workers = (HashSet<Object>) get(tpe, "workers");
        List<Long> ws = new ArrayList<>();
        synchronized (tpe) { for (Object w : workers) ws.add(state(w)); }
        Collections.sort(ws);
        System.out.println("   ThreadPoolExecutor.Worker state = 0 쉬는 중 · 1 작업 실행 중 (생성 직후 -1): 일꾼 2명 " + ws);
        go.countDown(); tpe.shutdown(); tpe.awaitTermination(1, TimeUnit.SECONDS);
    }

    // ───────────── ③ 대기 줄 들여다보기 ─────────────
    static void peekQueue() throws Exception {
        System.out.println("③ ReentrantLock의 대기 줄 — main이 락을 쥔 채 T1, T2, T3가 차례로 lock()");
        ReentrantLock lock = new ReentrantLock();
        Object sync = sync(lock);
        System.out.println("   아무도 안 기다릴 때: " + queue(sync));
        lock.lock();
        List<Thread> ts = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            Thread t = new Thread(() -> { lock.lock(); try { sleep(150); } finally { lock.unlock(); } }, "T" + i);
            ts.add(t); t.start(); sleep(50);
        }
        System.out.println("   state=" + state(sync) + " 주인=" + ((Thread) get(sync, "exclusiveOwnerThread")).getName());
        System.out.println("   " + queue(sync));
        lock.unlock(); sleep(40);
        System.out.println("   main이 unlock()하고 40 ms 뒤: state=" + state(sync) + " 주인=" + ((Thread) get(sync, "exclusiveOwnerThread")).getName());
        System.out.println("   " + queue(sync));
        for (Thread t : ts) t.join();

        System.out.println("   공유 모드 — CountDownLatch(1)을 두 스레드가 await():");
        CountDownLatch cdl = new CountDownLatch(1);
        Thread[] w = { new Thread(() -> { try { cdl.await(); } catch (InterruptedException e) { } }, "W1"),
                       new Thread(() -> { try { cdl.await(); } catch (InterruptedException e) { } }, "W2") };
        for (Thread t : w) { t.start(); sleep(30); }
        System.out.println("   " + queue(sync(cdl)));
        cdl.countDown(); for (Thread t : w) t.join();

        System.out.println("   취소 — 락을 쥔 동안 5개 스레드가 tryLock(100 ms):");
        lock.lock();
        AtomicInteger failed = new AtomicInteger();
        List<Thread> tt = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Thread t = new Thread(() -> { try { if (!lock.tryLock(100, TimeUnit.MILLISECONDS)) failed.incrementAndGet(); else lock.unlock(); } catch (InterruptedException e) { } }, "C" + i);
            tt.add(t); t.start();
        }
        sleep(50);
        System.out.println("   50 ms: getQueueLength=" + lock.getQueueLength() + " · 줄의 노드 " + count(sync) + "개");
        for (Thread t : tt) t.join();
        System.out.println("   시간 초과 뒤: 실패 " + failed.get() + " · getQueueLength=" + lock.getQueueLength() + " · 줄의 노드 " + count(sync) + "개 → " + queue(sync));
        lock.unlock();
    }
    static int count(Object aqs) { int c = 0; Object h = get(aqs, "head"); for (Object n = h == null ? null : get(h, "next"); n != null; n = get(n, "next")) c++; return c; }

    // ───────────── ④ 직접 만든 동기화 도구 ─────────────
    /** 재진입이 안 되는 상호 배제 락 — AQS 문서의 예제와 같은 모양 */
    static final class Mutex {
        private static final class Sync extends AbstractQueuedSynchronizer {
            @Override protected boolean tryAcquire(int ignore) {
                if (compareAndSetState(0, 1)) { setExclusiveOwnerThread(Thread.currentThread()); return true; }
                return false;
            }
            @Override protected boolean tryRelease(int ignore) {
                if (getState() == 0) throw new IllegalMonitorStateException();
                setExclusiveOwnerThread(null);
                setState(0);                       // volatile 쓰기 — 이 앞의 쓰기가 다음 주인에게 보여요
                return true;
            }
            @Override protected boolean isHeldExclusively() { return getState() == 1 && getExclusiveOwnerThread() == Thread.currentThread(); }
            Condition newCondition() { return new ConditionObject(); }
        }
        private final Sync sync = new Sync();
        void lock() { sync.acquire(1); }
        boolean tryLock(long ms) throws InterruptedException { return sync.tryAcquireNanos(1, TimeUnit.MILLISECONDS.toNanos(ms)); }
        void unlock() { sync.release(1); }
        Condition newCondition() { return sync.newCondition(); }
    }

    static long counter;
    /** 새 JVM에서 한 종류만 3번 돌려 가장 빠른 값(ms)과 결과를 돌려줘요 — 같은 JVM에서 이어 재면 순서에 따라 2~5배씩 흔들렸어요 */
    static String countOnce(int k) throws Exception {
        Mutex m = new Mutex(); ReentrantLock rl = new ReentrantLock(); Object mon = new Object();
        long best = Long.MAX_VALUE; long result = 0;
        for (int rep = 0; rep < 3; rep++) {
            counter = 0;
            Runnable r = () -> {
                for (int i = 0; i < 5_000_000; i++) {
                    if (k == 0) { m.lock(); try { counter++; } finally { m.unlock(); } }
                    else if (k == 1) { rl.lock(); try { counter++; } finally { rl.unlock(); } }
                    else synchronized (mon) { counter++; }
                }
            };
            Thread x = new Thread(r), y = new Thread(r);
            long t0 = System.nanoTime(); x.start(); y.start(); x.join(); y.join();
            best = Math.min(best, System.nanoTime() - t0); result = counter;
        }
        return (best / 1_000_000) + " " + result;
    }

    static void homemade() throws Exception {
        System.out.println("④ AQS로 만든 Mutex(메서드 3개) — 스레드 2개 × 500만 번 증가 (종류마다 새 JVM 5개, 각 JVM에서 3번 중 가장 빠른 값)");
        String[] names = { "직접 만든 Mutex", "ReentrantLock", "synchronized" };
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        for (int kind = 0; kind < 3; kind++) {
            List<Long> ms = new ArrayList<>(); String result = "";
            for (int j = 0; j < 5; j++) {
                Process p = new ProcessBuilder(java, "-cp", System.getProperty("java.class.path"), "AqsDemo", "child-count", String.valueOf(kind)).redirectErrorStream(true).start();
                String out = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).findFirst().orElse("? ?");
                p.waitFor();
                String[] f = out.trim().split(" ");
                ms.add(Long.parseLong(f[0])); result = f[1];
            }
            Collections.sort(ms);
            System.out.printf("   %-16s 결과 %,d (기대 10,000,000) · 중앙값 %,d ms (%,d~%,d)%n", names[kind], Long.parseLong(result), ms.get(2), ms.get(0), ms.get(4));
        }
        Mutex m = new Mutex();
        m.lock();
        boolean again = m.tryLock(100);
        System.out.println("   Mutex를 쥔 스레드가 다시 tryLock(100 ms) → " + again + " (재진입 규칙을 안 썼으니 자기 자신을 기다림)");
        Condition c = m.newCondition();
        long t0 = System.nanoTime();
        boolean signalled = c.await(50, TimeUnit.MILLISECONDS);
        System.out.printf("   Mutex의 Condition.await(50 ms) → %s, %.0f ms 뒤 돌아옴 (ConditionObject는 공짜로 따라와요)%n", signalled, (System.nanoTime() - t0) / 1e6);
        m.unlock();
        try { m.unlock(); } catch (IllegalMonitorStateException e) { System.out.println("   안 쥔 Mutex를 unlock() → IllegalMonitorStateException (tryRelease에서 던짐)"); }
    }

    // ───────────── ⑤ 공유 모드의 연쇄 깨우기 ─────────────
    /** 한 번 열리면 계속 열려 있는 문 — AQS 문서의 BooleanLatch */
    static final class OneShotLatch extends AbstractQueuedSynchronizer {
        @Override protected int tryAcquireShared(int ignore) { return getState() != 0 ? 1 : -1; }
        @Override protected boolean tryReleaseShared(int ignore) { setState(1); return true; }
    }

    static void sharedChain() throws Exception {
        System.out.println("⑤ 공유 모드 — 직접 만든 OneShotLatch를 스레드 8개가 차례로 기다리다 한 번에 풀려날 때");
        for (int round = 0; round < 3; round++) {
            OneShotLatch latch = new OneShotLatch();
            int n = 8;
            long[] woke = new long[n];
            Thread[] ts = new Thread[n];
            for (int i = 0; i < n; i++) {
                final int me = i;
                ts[i] = new Thread(() -> { latch.acquireShared(1); woke[me] = System.nanoTime(); }, "L" + i);
                ts[i].start(); sleep(15);
            }
            long t0 = System.nanoTime();
            latch.releaseShared(1);
            for (Thread t : ts) t.join();
            Integer[] order = new Integer[n];
            for (int i = 0; i < n; i++) order[i] = i;
            Arrays.sort(order, Comparator.comparingLong(i -> woke[i]));
            StringBuilder sb = new StringBuilder();
            for (int i : order) sb.append(String.format("L%d %.0f · ", i, (woke[i] - t0) / 1e3));
            System.out.println("   " + (round + 1) + "회차 깨어난 순서와 μs: " + sb.substring(0, sb.length() - 3));
        }
    }

    // ───────────── ⑥ Condition: 대기 줄이 두 개 ─────────────
    static void conditionQueues() throws Exception {
        System.out.println("⑥ Condition 대기실(조건 줄)과 락 대기 줄(동기화 줄)");
        ReentrantLock lock = new ReentrantLock();
        Condition cond = lock.newCondition();
        List<Thread> ts = new ArrayList<>();
        List<String> log = Collections.synchronizedList(new ArrayList<>());
        Thread deep = new Thread(() -> {
            lock.lock(); lock.lock(); lock.lock();
            try {
                log.add("D가 await 직전 보유 " + lock.getHoldCount());
                cond.awaitUninterruptibly();
                log.add("D가 깨어난 뒤 보유 " + lock.getHoldCount());
            } finally { lock.unlock(); lock.unlock(); lock.unlock(); }
        }, "D");
        ts.add(deep); deep.start(); sleep(30);
        for (int i = 1; i <= 2; i++) {
            Thread t = new Thread(() -> { lock.lock(); try { cond.awaitUninterruptibly(); } finally { lock.unlock(); } }, "A" + i);
            ts.add(t); t.start(); sleep(30);
        }
        System.out.println("   D가 락을 3번 잡고 await 중인데 락은? isLocked=" + lock.isLocked() + " (await가 3번 모두 풀어 둠)");
        lock.lock();
        Object sync = sync(lock);
        System.out.printf("   signalAll 전 : 조건 줄 %d명 · 락 대기 줄 %d명 · 상태 %s%n", lock.getWaitQueueLength(cond), lock.getQueueLength(), states(ts));
        cond.signalAll();
        System.out.printf("   signalAll 후 : 조건 줄 %d명 · 락 대기 줄 %d명 · 상태 %s (main이 아직 락을 쥠)%n", lock.getWaitQueueLength(cond), lock.getQueueLength(), states(ts));
        System.out.println("   " + queue(sync));
        lock.unlock();
        for (Thread t : ts) t.join();
        log.forEach(s -> System.out.println("   " + s));
    }
    static String states(List<Thread> ts) { return ts.stream().map(t -> t.getName() + ":" + t.getState()).collect(Collectors.joining(" ")); }

    // ───────────── ⑦ LockSupport: park/unpark ─────────────
    static volatile int turn;
    static void lockSupport() throws Exception {
        System.out.println("⑦ LockSupport — AQS가 스레드를 재우고 깨우는 유일한 수단");
        Thread me = Thread.currentThread();
        LockSupport.unpark(me); LockSupport.unpark(me);
        long t0 = System.nanoTime(); LockSupport.park();
        long t1 = System.nanoTime(); LockSupport.parkNanos(100_000_000);
        long t2 = System.nanoTime();
        System.out.printf("   unpark 2번 뒤 park() → %.3f ms 만에 돌아옴 · 다시 parkNanos(100 ms) → %.0f ms (허가는 쌓이지 않고 1장)%n", (t1 - t0) / 1e6, (t2 - t1) / 1e6);
        me.interrupt();
        t0 = System.nanoTime(); LockSupport.park(); t1 = System.nanoTime();
        System.out.printf("   인터럽트된 채 park() → %.3f ms 만에 돌아옴 · 인터럽트 플래그는? %s (지우지 않음)%n", (t1 - t0) / 1e6, Thread.interrupted());

        System.out.println("   두 스레드가 차례 주고받기 20만 번 — 깨우기(park/unpark) vs 바쁜 대기(onSpinWait)");
        for (int kind = 0; kind < 2; kind++) {
            long best = Long.MAX_VALUE;
            for (int rep = 0; rep < 3; rep++) {
                turn = 0;
                int N = 200_000;
                final int k = kind;
                Thread[] p = new Thread[2];
                for (int side = 0; side < 2; side++) {
                    final int s = side;
                    p[side] = new Thread(() -> {
                        Thread other = p[1 - s];
                        for (int i = 0; i < N; i++) {
                            while (turn != s) { if (k == 0) LockSupport.park(); else Thread.onSpinWait(); }
                            turn = 1 - s;
                            if (k == 0) LockSupport.unpark(other);
                        }
                    });
                }
                long s0 = System.nanoTime(); p[0].start(); p[1].start(); p[0].join(); p[1].join();
                best = Math.min(best, System.nanoTime() - s0);
            }
            System.out.printf("   %-24s 한 번 주고받는 데 %.2f μs%n", kind == 0 ? "park/unpark로 재우고 깨움" : "onSpinWait로 바쁜 대기", best / 1e3 / 200_000);
        }
    }
}
