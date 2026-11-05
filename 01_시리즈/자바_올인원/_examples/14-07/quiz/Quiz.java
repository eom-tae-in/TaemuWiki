import java.util.concurrent.locks.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ReentrantLock lock = new ReentrantLock();
        Condition c = lock.newCondition();
        StringBuilder sb = new StringBuilder();
        Thread t = new Thread(() -> {
            lock.lock();
            try { sb.append("A"); c.await(); sb.append("C"); }
            catch (InterruptedException e) { }
            finally { lock.unlock(); }
        });
        t.start();
        Thread.sleep(100);
        lock.lock();
        try {
            sb.append("B");
            System.out.print(lock.hasWaiters(c) + " ");
            c.signal();
            sb.append("D");
            System.out.print(lock.getHoldCount() + " " + lock.hasWaiters(c) + " " + lock.hasQueuedThread(t) + " ");
        } finally { lock.unlock(); }
        t.join();
        System.out.println(sb + " " + lock.isLocked());
    }
}
