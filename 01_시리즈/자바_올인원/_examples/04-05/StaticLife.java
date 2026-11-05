/**
 * 04-05 실습 — static은 언제 만들어지나 (클래스 초기화 시점)
 *   java StaticLife.java
 */
public class StaticLife {
    static class Config {
        static final int MAX = 10;                  // 컴파일 타임 상수
        static final long STARTED = System.nanoTime(); // 상수 아님(실행해야 앎)
        static int count;
        static {
            System.out.println("    ★ [Config의 static 블록 실행] count = " + count + " (아직 기본값)");
            count = 100;
        }
        static void hello() { System.out.println("    Config.hello(), count = " + count); }
    }

    public static void main(String[] args) {
        System.out.println("1) Config.MAX 읽기 → " + Config.MAX);
        System.out.println("2) new Config[3] (배열만)");
        Config[] arr = new Config[3];
        System.out.println("3) Config.class 꺼내기 → " + Config.class.getSimpleName());
        System.out.println("4) Config.hello() 호출");
        Config.hello();
        System.out.println("5) 다시 Config.hello() 호출");
        Config.hello();
        System.out.println("6) new Config() → 객체를 만들어도 static 블록은 다시 안 돎");
        new Config();
    }
}
