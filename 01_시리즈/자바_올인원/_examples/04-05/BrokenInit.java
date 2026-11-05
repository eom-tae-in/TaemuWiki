/**
 * 04-05 실습 — static 초기화가 실패하면: 처음엔 ExceptionInInitializerError, 그다음부턴 NoClassDefFoundError
 *   java BrokenInit.java
 */
public class BrokenInit {
    static class Settings {
        static final int PORT = Integer.parseInt(System.getProperty("app.port", "eighty"));  // 숫자가 아님!
        static int port() { return PORT; }
    }

    public static void main(String[] args) {
        for (int i = 1; i <= 2; i++) {
            try {
                System.out.println(Settings.port());
            } catch (Throwable t) {
                System.out.println(i + "번째 시도 → " + t);
                if (t.getCause() != null) System.out.println("        원인 → " + t.getCause());
            }
        }
    }
}
