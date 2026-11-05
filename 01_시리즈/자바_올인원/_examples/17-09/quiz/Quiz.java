public class Quiz {
    static double work(int n) { double s = 0; for (int i = 1; i <= n; i++) s += Math.sqrt(i); return s; }
    static void bench(int n) { work(n); }                       // 결과를 버림

    public static void main(String[] args) {
        for (int r = 0; r < 20_000; r++) bench(1_000);           // 데우기
        long t = System.nanoTime();
        for (int r = 0; r < 1_000; r++) bench(100_000);
        double usPerCall = (System.nanoTime() - t) / 1e3 / 1_000;
        System.out.println(usPerCall < 1 ? "거의 0" : "일함");
    }
}
