public class Quiz {
    static class A {
        String f = "fA";
        String who() { return "A"; }
        static String s() { return "sA"; }
        private String p() { return "pA"; }
        String callP() { return p(); }
    }
    static class B extends A {
        String f = "fB";
        @Override String who() { return "B"; }
        static String s() { return "sB"; }
        private String p() { return "pB"; }
    }

    @SuppressWarnings("static-access")
    public static void main(String[] args) {
        A x = new B();
        System.out.println(x.who() + " " + x.s() + " " + x.callP() + " " + x.f + " " + ((B) x).f);
    }
}
