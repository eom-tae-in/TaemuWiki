import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** 26-08 ⑨ 진짜 ART에서 돌릴 표본. art.sh가 javac → D8 → dalvikvm으로 실행해요 */
public class OnArt {
    sealed interface Shape permits Circle, Square { }
    record Circle(int r) implements Shape { }
    record Square(int side) implements Shape { }

    interface Call { Object run() throws Throwable; }

    static int area(Shape s) { return switch (s) { case Circle c -> 3 * c.r() * c.r(); case Square q -> q.side() * q.side(); }; }

    static void api(String name, Call c) {
        String r;
        try { r = String.valueOf(c.run()); }
        catch (Throwable e) { r = "✗ " + e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()).split("; in class ")[0]; }
        System.out.println("  " + name + " → " + r);
    }

    public static void main(String[] args) {
        System.out.println("  java.vm.name " + System.getProperty("java.vm.name") + " " + System.getProperty("java.vm.version")
                + " · java.version " + System.getProperty("java.version") + " · 클래스 로더 " + OnArt.class.getClassLoader().getClass().getSimpleName());
        Runnable lambda = () -> { };
        System.out.println("  언어 기능: " + new Circle(2) + " · 패턴 switch " + area(new Circle(2)) + ", " + area(new Square(3))
                + " · 람다 " + lambda.getClass().getName() + " · record의 부모 " + Circle.class.getSuperclass().getName());
        List<Integer> l = new ArrayList<>(List.of(3, 1, 2));
        api("List.of(1, 2)                   (9) ", () -> List.of(1, 2));
        api("\" \".isBlank()                   (11)", () -> " ".isBlank());
        api("Stream.toList()                 (16)", () -> Stream.of(1, 2).toList());
        api("Math.clamp(50L, 0, 10)          (21)", () -> Math.clamp(50L, 0, 10));
        api("List.getFirst()                 (21)", () -> l.getFirst());
        api("List.reversed()                 (21)", () -> l.reversed());
        api("StringBuilder.repeat(\"ab\", 2)   (21)", () -> new StringBuilder().repeat("ab", 2));
        api("Thread.ofVirtual()              (21)", () -> Thread.ofVirtual().getClass().getName());
        api("java.net.http.HttpClient        (11)", () -> Class.forName("java.net.http.HttpClient"));
        api("java.lang.management            (5) ", () -> Class.forName("java.lang.management.ManagementFactory"));
        api("java.lang.classfile.ClassFile   (24)", () -> Class.forName("java.lang.classfile.ClassFile"));
    }
}
