public class Quiz {
    static class Cfg {
        static final int LIMIT = 10;                         // 컴파일 시간 상수
        static final int PORT = Integer.parseInt("80a");     // 초기화 때 예외
        static int port() { return PORT; }
    }

    public static void main(String[] args) {
        System.out.println(Cfg.LIMIT);
        for (int i = 0; i < 2; i++) {
            try { System.out.println(Cfg.port()); }
            catch (Throwable e) { System.out.println(e.getClass().getSimpleName()); }
        }
        try { System.out.println(Class.forName("Quiz$Cfg").getSimpleName()); }
        catch (Throwable e) { System.out.println(e.getClass().getSimpleName()); }
        try { System.out.println(Class.forName("Quiz$Nope")); }
        catch (Throwable e) { System.out.println(e.getClass().getSimpleName()); }
    }
}
