/** 13-02 퀴즈 2 확인: run과 start, 가상 스레드의 기본값 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Thread t = new Thread(() -> System.out.print(Thread.currentThread().getName() + " "), "A");
        t.run();
        t.start();
        t.join();
        System.out.print(t.getState() + " ");
        Thread v = Thread.ofVirtual().unstarted(() -> { });
        System.out.println(v.isDaemon() + " " + v.getName().isEmpty() + " " + v.getState());
    }
}
