package app;

public class Main {
    public static void main(String[] args) {
        System.out.println("app.Main 실행 · 로더 " + Main.class.getClassLoader().getName()
                + " · 클래스 경로 " + System.getProperty("java.class.path"));
        System.out.println(lib.Greeting.hello("민수"));
    }
}
