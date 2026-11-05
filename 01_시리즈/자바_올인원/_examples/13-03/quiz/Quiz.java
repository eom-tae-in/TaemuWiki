/** 13-03 퀴즈 2 확인: wait/notify를 따라가며 상태 읽기 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Object m = new Object();
        Thread t = new Thread(() -> { synchronized (m) { try { m.wait(); } catch (InterruptedException e) { } } });
        System.out.print(t.getState() + " ");
        t.start();
        Thread.sleep(100);
        System.out.print(t.getState() + " ");
        synchronized (m) {
            m.notify();
            Thread.sleep(100);
            System.out.print(t.getState() + " ");
        }
        t.join();
        System.out.println(t.getState());
    }
}
