/**
 * 04-06 🔬 — 상수는 먼저, default 메서드가 있는 인터페이스도 먼저, 로거 순서 사고
 *   java MorePuzzles.java
 */
public class MorePuzzles {
    static class S1 { static final S1 INSTANCE = new S1(); static final int base = 100; final int value; S1() { value = base + 1; } }
    static class Svc {
        static final Svc INSTANCE = new Svc();
        private static final java.util.logging.Logger log = java.util.logging.Logger.getLogger("svc");
        Svc() { log.info("서비스 준비"); }
    }
    interface WithDefault { int X = MorePuzzles.log("WithDefault 초기화"); default void m() {} }
    interface NoDefault { int Y = MorePuzzles.log("NoDefault 초기화"); }
    static class Impl implements WithDefault, NoDefault { static { log("Impl 초기화"); } }
    static int log(String s) { System.out.println("  " + s); return 1; }
    public static void main(String[] a) {
        System.out.println("상수 base일 때 value = " + S1.INSTANCE.value);
        new Impl();
        try { Svc.INSTANCE.hashCode(); } catch (Throwable t) { System.out.println(t + " ← 원인: " + t.getCause()); }
    }
}
