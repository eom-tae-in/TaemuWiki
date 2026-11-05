/** 11-06 퀴즈 1 — 같은 모양의 람다, 같은 객체일까 같은 클래스일까 */
public class Q1 {
    static Runnable a() { return () -> {}; }
    static Runnable b() { return () -> {}; }
    public static void main(String[] args) {
        System.out.println((a() == a()) + " " + (a().getClass() == b().getClass()));
    }
}
