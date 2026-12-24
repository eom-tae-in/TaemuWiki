import java.util.concurrent.*;
import java.util.concurrent.locks.*;
import static java.util.concurrent.TimeUnit.MILLISECONDS;

/** ReentrantLock이 synchronized보다 더 해 주는 일과, 대신 우리가 책임져야 하는 일이에요. */
public class LockTools {
    static final long T0 = System.nanoTime();
    static void log(String s) { System.out.printf("%4dms %-6s %s%n", (System.nanoTime() - T0) / 1_000_000 / 50 * 50, Thread.currentThread().getName(), s); }

    // #region tryLock
    static boolean takeWithin(ReentrantLock lock, long millis)
            throws InterruptedException {
        if (!lock.tryLock(millis, MILLISECONDS)) return false;   // 못 얻으면 포기
        try {
            return true;                    // 여기서 자전거를 바꿔요
        } finally {
            lock.unlock();                  // 예외가 나도 반드시 돌려줘요
        }
    }
    // #endregion

    // #region noFinally
    static void careless(ReentrantLock lock) {
        lock.lock();
        if (true) throw new IllegalStateException("승인 기록 실패");
        lock.unlock();                      // 여기까지 오지 못해요
    }
    // #endregion

    // #region reentrant
    static synchronized int outer() { return inner() + 1; }   // 이미 가진 락이라
    static synchronized int inner() { return 1; }              // 또 들어갈 수 있어요
    // #endregion

    public static void main(String[] args) throws Exception {
        System.out.println("[재진입] outer() = " + outer());

        System.out.println("[시간 한도] 락을 500ms 동안 쥔 스레드가 있을 때");
        var lock = new ReentrantLock();
        var holding = new CountDownLatch(1);
        var holder = new Thread(() -> {
            lock.lock();
            try { holding.countDown(); Thread.sleep(500); } catch (InterruptedException e) { } finally { lock.unlock(); }
        }, "쥔쪽");
        holder.start(); holding.await();
        long t = System.nanoTime();
        System.out.println("   200ms만 기다림: " + takeWithin(lock, 200) + " (" + (System.nanoTime() - t) / 100_000_000 * 100 + "ms대)");
        System.out.println("   1000ms까지 기다림: " + takeWithin(lock, 1000));
        holder.join();

        System.out.println("[인터럽트] 락을 기다리는 스레드에 interrupt()를 보냈을 때");
        interruptWaiting("synchronized", false);
        interruptWaiting("lockInterruptibly", true);

        System.out.println("[finally 없음] 예외가 난 스레드가 끝난 뒤");
        var leaked = new ReentrantLock();
        var bad = new Thread(() -> careless(leaked), "부주의");
        bad.setUncaughtExceptionHandler((th, e) -> System.out.println("   예외: " + e.getMessage()));
        bad.start(); bad.join();
        System.out.println("   스레드는 " + bad.getState() + ", 락은 아직 잠김=" + leaked.isLocked() + ", 다른 스레드의 tryLock=" + leaked.tryLock());
    }

    static void interruptWaiting(String name, boolean interruptible) throws Exception {
        var monitor = new Object(); var lock = new ReentrantLock();
        var held = new CountDownLatch(1); var release = new CountDownLatch(1);
        var owner = new Thread(() -> {
            lock.lock();
            try { synchronized (monitor) { held.countDown(); release.await(); } } catch (InterruptedException e) { } finally { lock.unlock(); }
        });
        owner.start(); held.await();
        var waiter = new Thread(() -> {
            try {
                if (interruptible) { lock.lockInterruptibly(); lock.unlock(); } else synchronized (monitor) { }
            } catch (InterruptedException e) { /* 기다림을 그만뒀어요 */ }
        });
        waiter.start();
        while (waiter.getState() != Thread.State.BLOCKED && waiter.getState() != Thread.State.WAITING) Thread.sleep(5);
        waiter.interrupt();
        waiter.join(300);
        System.out.printf("   %-18s %s%n", name + ":", waiter.isAlive() ? "계속 기다려요 (" + waiter.getState() + ")" : "바로 그만뒀어요");
        release.countDown(); owner.join(); waiter.join();
    }
}
