public class Quiz {
    static StringBuilder log = new StringBuilder();
    static int mark(String s) { log.append(s); return 1; }
    interface I { int A = mark("I"); }
    interface J { int B = mark("J"); default void d() { } }
    static class P { static { mark("P"); } static int x = mark("x"); }
    static class C extends P implements I, J { static { mark("C"); } static final int K = 7; static final Integer L = 8; }

    public static void main(String[] args) {
        int k = C.K;
        mark("|");
        Object[] arr = new C[2];
        mark("|");
        Integer l = C.L;
        mark("|");
        int i = I.A;
        System.out.println(log + " " + k + " " + arr.length + " " + l + " " + i);
    }
}
