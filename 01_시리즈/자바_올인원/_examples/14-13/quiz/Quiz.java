import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Quiz {
    public static void main(String[] args) throws Exception {
        Semaphore s = new Semaphore(2);
        boolean a = s.tryAcquire();
        boolean b = s.tryAcquire(2);
        s.release(3);
        int p = s.availablePermits();

        CountDownLatch l = new CountDownLatch(2);
        l.countDown(); l.countDown(); l.countDown();
        boolean open = l.await(0, TimeUnit.MILLISECONDS);

        AtomicInteger trips = new AtomicInteger();
        CyclicBarrier cb = new CyclicBarrier(1, trips::incrementAndGet);
        cb.await();
        cb.await();

        Phaser ph = new Phaser(1);
        int arrivedAt = ph.arrive();
        int now = ph.getPhase();
        ph.arriveAndDeregister();

        System.out.println(a + " " + b + " " + p + " " + l.getCount() + " " + open + " " + trips.get()
                + " " + arrivedAt + " " + now + " " + ph.isTerminated());
    }
}
