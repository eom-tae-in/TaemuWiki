public class Quiz {
    static final int LINE = 64;
    static long line(long base, int i) { return (base + 8L * i) / LINE; }   // long 하나 = 8바이트

    public static void main(String[] args) {
        long base = 1000;                       // arr[0]이 있는 주소라고 가정
        int[] idx = { 0, 2, 3, 10 };
        StringBuilder sb = new StringBuilder();
        for (int i : idx) sb.append(line(base, i)).append(' ');
        boolean a = line(base, 0) == line(base, 3);
        boolean b = line(base, 3) == line(base, 10);
        System.out.println(sb.toString().trim() + " " + a + " " + b);
    }
}
