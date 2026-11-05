/** 정적 초기화가 실패한 클래스를 두 번 쓰면? */
public class InitFail {
    static class Config {
        static final int PORT = Integer.parseInt(System.getProperty("port", "eighty"));  // 실패!
    }

    public static void main(String[] args) {
        for (int i = 1; i <= 2; i++) {
            try {
                System.out.println(Config.PORT);
            } catch (Throwable t) {
                System.out.println(i + "번째: " + t);
                for (Throwable c = t.getCause(); c != null; c = c.getCause())
                    System.out.println("    원인: " + c);
            }
        }
    }
}
