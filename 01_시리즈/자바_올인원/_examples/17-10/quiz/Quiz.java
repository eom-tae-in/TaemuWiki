import java.util.*;

public class Quiz {
    /** 가장 가까운 순위(nearest-rank) 방식의 p99 */
    static double p99(double[] x) {
        double[] s = x.clone();
        Arrays.sort(s);
        return s[(int) Math.ceil(0.99 * s.length) - 1];
    }

    public static void main(String[] args) {
        double[] a = new double[100], b = new double[100];
        Arrays.fill(a, 10);                 // 서버 A: 요청 100개 모두 10 ms
        Arrays.fill(b, 10);
        b[0] = b[1] = 500;                  // 서버 B: 100개 중 2개가 500 ms
        double[] all = new double[200];
        System.arraycopy(a, 0, all, 0, 100);
        System.arraycopy(b, 0, all, 100, 100);
        System.out.println(p99(a) + " " + p99(b) + " " + (p99(a) + p99(b)) / 2 + " " + p99(all));
    }
}
