public class Quiz {
    static final class Box {
        private final int v;
        Box(int v) { this.v = v; }
        int get() { return v; }
    }

    static long sum(int n) {
        long s = 0;
        for (int i = 0; i < n; i++) s += i;
        return s;
    }

    public static void main(String[] args) {
        Box box = new Box(3);
        long acc = 0;
        for (int i = 0; i < 1000; i++) acc += box.get() + sum(50);
        System.out.println(acc);
    }
}
