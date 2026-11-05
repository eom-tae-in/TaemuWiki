public class Quiz {
    static int f() { int x = 1; try { return x; } finally { x = 2; } }
    static String h(String s) { switch (s) { case "Aa": return "A"; case "BB": return "B"; default: return "?"; } }
    static Integer box(int v) { return v; }

    public static void main(String[] args) {
        System.out.println(f() + " " + h("BB") + " " + h("Ab") + " "
                + (box(127) == box(127)) + " " + (box(128) == box(128)));
    }
}
