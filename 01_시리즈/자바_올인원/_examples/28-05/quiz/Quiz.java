public class Quiz {
    static int f() {
        try { return 1; } finally { System.out.print("finally "); }
    }

    @SuppressWarnings("finally")
    static int g() {
        try { throw new RuntimeException("lost"); } finally { return 2; }
    }

    static class P {
        P() { hello(); }
        void hello() { System.out.print("P "); }
    }

    static class C extends P {
        String s = "set";
        @Override void hello() { System.out.print("C:" + s + " "); }
    }

    public static void main(String[] args) {
        System.out.println(f() + " " + g());

        new C();
        System.out.println();

        String a = "ja" + "va", b = "java", c = new String("java");
        String half = "ja";
        String d = half + "va";
        System.out.println((a == b) + " " + (b == c) + " " + (b == d) + " " + (b == d.intern()));

        char x = 'a';
        x += 1;
        int y = 'a' + 1;
        System.out.println(x + " " + y + " " + (char) y + 1);
    }
}
