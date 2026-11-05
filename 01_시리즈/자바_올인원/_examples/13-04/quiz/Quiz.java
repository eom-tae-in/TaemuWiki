/** 13-04 퀴즈 2 확인: 인터럽트 표시가 켜지고 지워지는 순간 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Thread.currentThread().interrupt();
        System.out.print(Thread.interrupted() + " ");
        System.out.print(Thread.currentThread().isInterrupted() + " ");
        Thread.currentThread().interrupt();
        try { Thread.sleep(1000); System.out.print("slept "); }
        catch (InterruptedException e) { System.out.print("IE " + Thread.currentThread().isInterrupted() + " "); }
        Thread w = new Thread(() -> { try { Thread.sleep(500); } catch (InterruptedException e) { System.out.print("woke "); } });
        w.start();
        w.interrupt();
        w.join();
        System.out.println(w.isAlive());
    }
}
