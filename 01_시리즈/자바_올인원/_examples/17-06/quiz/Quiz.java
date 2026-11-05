import java.util.*;

public class Quiz {
    static volatile boolean stop;

    static double heavy(double h, int i) {          // 제곱근·나눗셈이 이어지는 무거운 계산
        h = Math.sqrt(h + i) / 1.0001 + 0.3;
        h = Math.sqrt(h + 2) / 1.0003 + 0.7;
        h = Math.sqrt(h + 3) / 1.0007 + 0.1;
        h = Math.sqrt(h + 5) / 1.0011 + 0.9;
        return h;
    }
    static long light(int i) { return i ^ 0x5bd1; }  // 가벼운 계산
    static double outer(int n) {
        double h = 1;
        long t = 0;
        for (int i = 0; i < n; i++) { h = heavy(h, i); t += light(i); }
        return h + t;
    }

    public static void main(String[] args) throws Exception {
        Thread w = new Thread(() -> { double s = 0; while (!stop) s += outer(1 << 20); if (s == 42) System.out.print("!"); });
        w.start();
        Thread.sleep(1000);
        Map<String, Integer> top = new HashMap<>();
        for (int k = 0; k < 500; k++) {
            StackTraceElement[] st = w.getStackTrace();
            if (st.length > 0) top.merge(st[0].getMethodName(), 1, Integer::sum);
            Thread.sleep(2);
        }
        stop = true;
        w.join();
        System.out.println(top.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey());
    }
}
