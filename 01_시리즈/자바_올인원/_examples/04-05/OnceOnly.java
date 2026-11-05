/**
 * 04-05 실습 — 여러 스레드가 동시에 첫 사용을 해도 static 초기화는 딱 한 번
 *   java OnceOnly.java
 */
public class OnceOnly {
    static class Heavy {
        static final Heavy INSTANCE;
        static {
            System.out.println("  static 블록 실행 (" + Thread.currentThread().getName() + ")");
            try { Thread.sleep(200); } catch (InterruptedException e) { throw new RuntimeException(e); }
            INSTANCE = new Heavy();
        }
    }
    public static void main(String[] args) throws Exception {
        Thread[] ts = new Thread[8];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = Thread.ofPlatform().name("t" + i).start(() -> {
                Heavy h = Heavy.INSTANCE;                 // 8개 스레드가 거의 동시에 첫 사용
                if (h == null) System.out.println("  null을 봤다!");
            });
        }
        for (Thread t : ts) t.join();
        System.out.println("8개 스레드 모두 같은 INSTANCE를 받음, static 블록은 한 번만");
    }
}
