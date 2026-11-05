/**
 * 02-08 실습 — JVM은 언제 끝날까? (main이 끝나도 바로 안 끝나는 경우)
 *
 *   java Bye.java            → 일반 스레드가 끝날 때까지 기다렸다가 종료
 *   java Bye.java daemon     → 데몬 스레드는 기다려 주지 않음
 *   java Bye.java boom; echo "종료 코드 = $?"   → main에서 예외 → 종료 코드 1
 */
public class Bye {
    public static void main(String[] args) throws Exception {
        boolean daemon = args.length > 0 && args[0].equals("daemon");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("🔔 셧다운 훅: 정리하고 끝낼게요")));

        Thread worker = new Thread(() -> {
            try { Thread.sleep(500); } catch (InterruptedException e) { return; }
            System.out.println("🧵 일꾼 스레드: 일 끝!");
        });
        worker.setDaemon(daemon);
        worker.start();

        if (args.length > 0 && args[0].equals("boom")) throw new IllegalStateException("main에서 터짐");
        System.out.println("🏁 main 메서드 끝 (데몬 일꾼? " + daemon + ")");
    }
}
