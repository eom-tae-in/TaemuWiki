/** 13-08 퀴즈 2 확인: wait가 락을 놓고 notify는 놓지 않는 순서 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Object lock = new Object();
        StringBuffer log = new StringBuffer();
        Thread t = new Thread(() -> {
            synchronized (lock) {
                log.append("A");
                try { lock.wait(); } catch (InterruptedException e) { }
                log.append("C");
            }
        });
        t.start();
        Thread.sleep(100);
        synchronized (lock) {
            log.append("B");
            lock.notify();
            log.append("D");
        }
        t.join();
        System.out.println(log);
    }
}
