import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.concurrent.locks.*;

/**
 * 14-08 ReadWriteLock과 StampedLock.
 *   java RwDemo      → ①~⑥ 전부
 */
public class RwDemo {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    public static void main(String[] a) throws Exception {
        System.out.println("JDK " + Runtime.version() + ", 코어 " + Runtime.getRuntime().availableProcessors() + "개");
        throughput();
        writerWait();
        upgrade();
        stampedNotReentrant();
        optimisticConsistency();
        readCountLimit();
    }

    // ───────────── ① 읽기가 대부분일 때의 처리량 ─────────────
    interface Store { long read(); void write(long v); }
    static int N = 64;

    static final class SyncStore implements Store {
        final long[] data = new long[N];
        public synchronized long read() { long s = 0; for (long v : data) s += v; return s; }
        public synchronized void write(long v) { Arrays.fill(data, v); }
    }
    static final class RlStore implements Store {
        final long[] data = new long[N]; final ReentrantLock l = new ReentrantLock();
        public long read() { l.lock(); try { long s = 0; for (long v : data) s += v; return s; } finally { l.unlock(); } }
        public void write(long v) { l.lock(); try { Arrays.fill(data, v); } finally { l.unlock(); } }
    }
    static final class RwStore implements Store {
        final long[] data = new long[N]; final ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        public long read() { rw.readLock().lock(); try { long s = 0; for (long v : data) s += v; return s; } finally { rw.readLock().unlock(); } }
        public void write(long v) { rw.writeLock().lock(); try { Arrays.fill(data, v); } finally { rw.writeLock().unlock(); } }
    }
    static final class StampedReadStore implements Store {
        final long[] data = new long[N]; final StampedLock sl = new StampedLock();
        public long read() { long st = sl.readLock(); try { long s = 0; for (long v : data) s += v; return s; } finally { sl.unlockRead(st); } }
        public void write(long v) { long st = sl.writeLock(); try { Arrays.fill(data, v); } finally { sl.unlockWrite(st); } }
    }
    static final class StampedOptStore implements Store {
        final long[] data = new long[N]; final StampedLock sl = new StampedLock();
        public long read() {
            long st = sl.tryOptimisticRead();
            long s = 0; for (long v : data) s += v;          // 락 없이 읽고
            if (!sl.validate(st)) {                          // 그 사이 쓰기가 있었으면
                st = sl.readLock();                          // 비관적 읽기로 다시
                try { s = 0; for (long v : data) s += v; } finally { sl.unlockRead(st); }
            }
            return s;
        }
        public void write(long v) { long st = sl.writeLock(); try { Arrays.fill(data, v); } finally { sl.unlockWrite(st); } }
    }
    static final class SnapshotStore implements Store {
        volatile long[] data = new long[N];
        public long read() { long s = 0; for (long v : data) s += v; return s; }
        public synchronized void write(long v) { long[] d = new long[N]; Arrays.fill(d, v); data = d; }   // 새 배열을 만들어 통째로 교체
    }

    static void throughput() throws Exception {
        for (int n : new int[] { 64, 4096 }) {
            N = n;
            System.out.printf("① 읽는 스레드 3개 + 쓰는 스레드 1개(1 ms마다 쓰기), 1초 — 읽기 한 번에 long %,d개 합 (2번 중 좋은 값)%n", n);
            Map<String, java.util.function.Supplier<Store>> stores = new LinkedHashMap<>();
            stores.put("synchronized", SyncStore::new);
            stores.put("ReentrantLock", RlStore::new);
            stores.put("ReentrantReadWriteLock", RwStore::new);
            stores.put("StampedLock 비관적 읽기", StampedReadStore::new);
            stores.put("StampedLock 낙관적 읽기", StampedOptStore::new);
            stores.put("불변 스냅숏 + volatile (락 없는 읽기)", SnapshotStore::new);
            for (var e : stores.entrySet()) {
                long bestReads = 0, writes = 0;
                for (int rep = 0; rep < 2; rep++) {
                    Store st = e.getValue().get();
                    AtomicBoolean stop = new AtomicBoolean();
                    LongAdder reads = new LongAdder(); AtomicLong w = new AtomicLong();
                    List<Thread> ts = new ArrayList<>();
                    for (int r = 0; r < 3; r++) ts.add(new Thread(() -> { long c = 0, sum = 0; while (!stop.get()) { sum += st.read(); c++; } reads.add(c); if (sum == 42) System.out.print(""); }));
                    ts.add(new Thread(() -> { long v = 0; while (!stop.get()) { st.write(++v); w.incrementAndGet(); LockSupport.parkNanos(1_000_000); } }));
                    for (Thread t : ts) t.start();
                    Thread.sleep(1000); stop.set(true);
                    for (Thread t : ts) t.join();
                    if (reads.sum() > bestReads) { bestReads = reads.sum(); writes = w.get(); }
                }
                System.out.printf("   %-36s 읽기 %,12d번/초 · 쓰기 %,4d번%n", e.getKey(), bestReads, writes);
            }
        }
    }

    // ───────────── ② 쓰는 쪽은 얼마나 기다리나 ─────────────
    static void writerWait() throws Exception {
        System.out.println("② 읽는 스레드 3개가 쉬지 않고 읽기 락(각 50 μs)을 잡는 동안, 쓰는 스레드가 쓰기 락을 얻기까지 기다린 시간");
        for (int kind = 0; kind < 3; kind++) {
            ReentrantReadWriteLock rw = new ReentrantReadWriteLock(kind == 1);
            StampedLock sl = new StampedLock();
            AtomicBoolean stop = new AtomicBoolean();
            final int k = kind;
            List<Thread> readers = new ArrayList<>();
            for (int r = 0; r < 3; r++) readers.add(new Thread(() -> {
                while (!stop.get()) {
                    if (k < 2) { rw.readLock().lock(); try { busy(50); } finally { rw.readLock().unlock(); } }
                    else { long s = sl.readLock(); try { busy(50); } finally { sl.unlockRead(s); } }
                }
            }));
            for (Thread t : readers) t.start();
            Thread.sleep(50);
            int tries = k < 2 ? 200 : 10;
            long[] waits = new long[tries];
            int got = 0;
            for (int i = 0; i < tries; i++) {
                long t0 = System.nanoTime();
                if (k < 2) { rw.writeLock().lock(); waits[i] = System.nanoTime() - t0; rw.writeLock().unlock(); got++; }
                else { long s = sl.tryWriteLock(2, TimeUnit.SECONDS); waits[i] = System.nanoTime() - t0; if (s != 0) { sl.unlockWrite(s); got++; } }
                Thread.sleep(2);
            }
            stop.set(true);
            for (Thread t : readers) t.join();
            Arrays.sort(waits);
            System.out.printf("   %-34s 쓰기 시도 %3d번 중 얻음 %3d번 — 대기 p50 %,9.0f μs · 최대 %,9.0f μs%n",
                    k == 0 ? "ReentrantReadWriteLock() 비공정" : k == 1 ? "ReentrantReadWriteLock(true) 공정" : "StampedLock (tryWriteLock 2초 제한)", tries, got, waits[tries / 2] / 1e3, waits[tries - 1] / 1e3);
        }
    }
    static void busy(long micros) { long until = System.nanoTime() + micros * 1000; while (System.nanoTime() < until) { } }

    // ───────────── ③ 읽기 락 → 쓰기 락으로 올리기 ─────────────
    static void upgrade() throws Exception {
        System.out.println("③ 읽기 락을 쥔 채 쓰기 락을 얻으려 하면 (올리기) / 쓰기 락을 쥔 채 읽기 락 (내리기)");
        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        rw.readLock().lock();
        boolean up = rw.writeLock().tryLock(1, TimeUnit.SECONDS);
        System.out.println("   ReentrantReadWriteLock: 읽기 락 쥔 채 writeLock().tryLock(1초) → " + up + " (lock()이었다면 영원히 기다림 — 자기 자신과의 데드락)");
        rw.readLock().unlock();
        rw.writeLock().lock();
        rw.readLock().lock();                // 내리기: 쓰기 → 읽기는 됨
        rw.writeLock().unlock();
        System.out.println("   쓰기 락 쥔 채 readLock().lock() 후 쓰기 락 해제 → 읽기 락만 남음: 읽기 보유 " + rw.getReadHoldCount() + " · 쓰기 잠김? " + rw.isWriteLocked());
        rw.readLock().unlock();

        StampedLock sl = new StampedLock();
        long r = sl.readLock();
        long w = sl.tryConvertToWriteLock(r);
        System.out.println("   StampedLock: 읽기 스탬프를 tryConvertToWriteLock → " + (w != 0 ? "성공 (혼자 읽던 중이라)" : "실패"));
        sl.unlock(w != 0 ? w : r);
    }

    // ───────────── ④ StampedLock은 재진입이 안 됨 ─────────────
    static void stampedNotReentrant() throws Exception {
        System.out.println("④ 같은 스레드가 다시 잠그면");
        StampedLock sl = new StampedLock();
        long w = sl.writeLock();
        long again = sl.tryWriteLock(500, TimeUnit.MILLISECONDS);
        System.out.println("   StampedLock: writeLock 쥔 채 tryWriteLock(500 ms) → " + (again == 0 ? "0 (실패) — writeLock()이었다면 자기 자신을 영원히 기다림" : "성공?"));
        sl.unlockWrite(w);
        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        rw.writeLock().lock(); rw.writeLock().lock();
        System.out.println("   ReentrantReadWriteLock: 쓰기 락 두 번 → 보유 " + rw.getWriteHoldCount() + " (재진입 됨)");
        rw.writeLock().unlock(); rw.writeLock().unlock();
        try { sl.asReadLock().newCondition(); } catch (UnsupportedOperationException e) { System.out.println("   StampedLock.asReadLock().newCondition() → UnsupportedOperationException (Condition 없음)"); }
    }

    // ───────────── ⑤ 낙관적 읽기와 validate ─────────────
    static final class Point {
        final StampedLock sl = new StampedLock();
        int x, y;                                        // 규칙: 언제나 x == y
        void move(int v) { long s = sl.writeLock(); try { x = v; busyNs(200); y = v; } finally { sl.unlockWrite(s); } }
        int[] readNoValidate() { long s = sl.tryOptimisticRead(); int a = x; busyNs(100); int b = y; return new int[] { a, b }; }
        int[] readValidate() {
            long s = sl.tryOptimisticRead(); int a = x; busyNs(100); int b = y;
            if (!sl.validate(s)) { s = sl.readLock(); try { a = x; b = y; } finally { sl.unlockRead(s); } }
            return new int[] { a, b };
        }
    }
    static void busyNs(long ns) { long until = System.nanoTime() + ns; while (System.nanoTime() < until) { } }

    static void optimisticConsistency() throws Exception {
        System.out.println("⑤ 쓰는 스레드가 x = y를 계속 바꾸는 동안 낙관적으로 읽기 — 100만 번 중 x ≠ y를 본 횟수");
        for (int kind = 0; kind < 2; kind++) {
            Point p = new Point();
            AtomicBoolean stop = new AtomicBoolean();
            Thread writer = new Thread(() -> { int v = 0; while (!stop.get()) p.move(++v); });
            writer.start();
            int bad = 0;
            for (int i = 0; i < 1_000_000; i++) { int[] r = kind == 0 ? p.readNoValidate() : p.readValidate(); if (r[0] != r[1]) bad++; }
            stop.set(true); writer.join();
            System.out.printf("   %-34s x ≠ y %,7d번%n", kind == 0 ? "tryOptimisticRead만, validate 안 함" : "validate 실패 시 readLock으로 다시", bad);
        }
    }

    // ───────────── ⑥ 읽기 락의 개수 한도 ─────────────
    static void readCountLimit() {
        System.out.println("⑥ ReentrantReadWriteLock 읽기 락을 한 스레드가 계속 다시 잡으면");
        ReentrantReadWriteLock rw = new ReentrantReadWriteLock();
        int n = 0;
        try { while (true) { rw.readLock().lock(); n++; } }
        catch (Error e) { System.out.printf("   %,d번째까지 성공, 다음 번에 %s: %s%n", n, e.getClass().getSimpleName(), e.getMessage()); }
    }
}
