import java.util.function.*;

/** 11-06 퀴즈 2 — 컴파일하면 클래스 파일이 몇 개 생길까 */
public class Foo {
    Runnable r = () -> System.out.println("람다 1");
    Supplier<String> s = () -> "람다 2";
    Function<String, Integer> len = String::length;
    Runnable anon = new Runnable() { public void run() {} };
    void work() {
        class Local {}
        new Local();
    }
}
