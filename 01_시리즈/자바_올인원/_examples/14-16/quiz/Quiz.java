import java.util.concurrent.CountDownLatch;

public class Quiz {
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }

    public static void main(String[] args) throws Exception {
        Object mon = new Object();
        CountDownLatch latch = new CountDownLatch(1);
        Thread s = Thread.ofVirtual().start(() -> sleep(500));
        Thread w = Thread.ofVirtual().start(() -> { try { latch.await(); } catch (InterruptedException e) { } });
        Thread b;
        String during;
        synchronized (mon) {
            b = Thread.ofVirtual().start(() -> { synchronized (mon) { } });
            sleep(100);
            during = s.getState() + " " + w.getState() + " " + b.getState();
        }
        latch.countDown();
        s.join(); w.join(); b.join();
        System.out.println(during + " " + w.getState() + " " + s.isVirtual());
    }
}
