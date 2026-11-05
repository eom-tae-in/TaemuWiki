/** 안티패턴: InterruptedException 삼키기 → 스레드를 멈출 수 없게 돼요 */
public class SwallowInterrupt {
    static Thread worker(String name, boolean restore) {
        Thread t = new Thread(() -> {
            int rounds = 0;
            while (!Thread.currentThread().isInterrupted() && rounds < 20) {
                rounds++;
                try {
                    Thread.sleep(50);                                   // 일하는 척
                } catch (InterruptedException e) {
                    if (restore) Thread.currentThread().interrupt();    // ✅ 중단 요청을 되살림
                    // ❌ restore=false: 아무것도 안 함 → 중단 요청이 사라짐
                }
            }
            System.out.printf("  %-6s: %2d바퀴 돌고 종료%s%n", name, rounds, rounds >= 20 ? "  ← interrupt()를 무시하고 끝까지 돎" : "");
        }, name);
        t.start();
        return t;
    }
    public static void main(String[] args) throws Exception {
        Thread bad = worker("삼킴", false), good = worker("복원", true);
        Thread.sleep(120);
        System.out.println("120ms 후 두 스레드에 interrupt()");
        bad.interrupt(); good.interrupt();
        bad.join(); good.join();
    }
}
