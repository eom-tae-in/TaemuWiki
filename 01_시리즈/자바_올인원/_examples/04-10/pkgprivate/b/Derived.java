package b;

/**
 * 04-10 🔬 — 다른 패키지의 패키지 전용 메서드는 재정의되지 않는다
 *   javac -d out pkgprivate/a/Base.java pkgprivate/b/Derived.java && java -cp out b.Derived
 */
public class Derived extends a.Base {
    void hello() { System.out.println("  b.Derived.hello"); }            // 이름만 같은 "새 메서드"
    public static void main(String[] args) {
        System.out.println("new Derived().callHello() →");
        new Derived().callHello();
    }
}
