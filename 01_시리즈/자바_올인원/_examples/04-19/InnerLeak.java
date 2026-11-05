import java.util.ArrayList;
import java.util.List;

/**
 * 04-19 실습 — 내부 클래스가 바깥 객체를 붙잡아 생기는 누수
 *   java -Xmx512m InnerLeak.java
 */
public class InnerLeak {
    static final List<Object> LISTENERS = new ArrayList<>();      // 오래 사는 곳(GC 루트에서 닿음)

    static class Screen {
        final byte[] image = new byte[10 * 1024 * 1024];          // 10MB짜리 바깥 객체
        class ClickHandler { void onClick() { } }                 // 내부 클래스: 바깥을 안 써도 …?
        class UsingHandler { void onClick() { System.out.println(image.length); } }   // 바깥 필드를 씀
        static class StaticHandler { void onClick() { } }         // static 중첩: 바깥 참조 없음
    }

    static long usedMB() {
        System.gc(); System.gc();
        Runtime rt = Runtime.getRuntime();
        return (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
    }

    static void register(String label, java.util.function.Function<Screen, Object> make) {
        LISTENERS.clear();
        long before = usedMB();
        for (int i = 0; i < 20; i++) {
            Screen s = new Screen();                              // 화면을 만들고
            LISTENERS.add(make.apply(s));                         // 핸들러만 등록하고, 화면은 버림
        }
        System.out.printf("  %-28s 화면 20개를 버린 뒤 남은 메모리: +%d MB%n", label, usedMB() - before);
    }

    public static void main(String[] args) {
        register("내부 클래스(바깥 사용)", s -> s.new UsingHandler());
        register("내부 클래스(바깥 안 씀)", s -> s.new ClickHandler());
        register("static 중첩 클래스", s -> new Screen.StaticHandler());
        register("람다(바깥 사용)", s -> (Runnable) () -> System.out.println(s.image.length));
    }
}
