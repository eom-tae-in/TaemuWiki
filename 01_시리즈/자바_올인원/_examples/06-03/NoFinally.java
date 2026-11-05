/** finally가 "항상" 실행되지는 않는 경우: JVM 자체가 멈출 때 */
public class NoFinally {
    public static void main(String[] args) throws Exception {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.println("셧다운 훅은 실행돼요")));

        Thread daemon = new Thread(() -> {
            try { Thread.sleep(10_000); }
            catch (InterruptedException e) { }
            finally { System.out.println("데몬 스레드의 finally (안 나와요)"); }
        });
        daemon.setDaemon(true);                 // 데몬: JVM이 기다려 주지 않는 스레드
        daemon.start();

        try {
            System.out.println("main: System.exit(0) 호출");
            System.exit(0);
        } finally {
            System.out.println("main의 finally (안 나와요)");
        }
    }
}
