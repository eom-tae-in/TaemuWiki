import java.util.Arrays;
import java.util.Locale;

public class Quiz {
    static double amdahl(double s, int n) { return 1 / (s + (1 - s) / n); }

    public static void main(String[] args) {
        System.out.println(String.format(Locale.ROOT, "%.2f %.2f %.2f", amdahl(0.1, 2), amdahl(0.1, 8), amdahl(0.1, 1_000_000)));

        double lambda = 200, w = 0.05;                  // 초당 200건, 한 건에 평균 0.05초
        System.out.println(Math.round(lambda * w) + " " + (int) Math.ceil(lambda * w / 0.7));

        StringBuilder sb = new StringBuilder();
        for (double rho : new double[]{0.5, 0.9, 0.99}) sb.append(String.format(Locale.ROOT, "%.1f ", 1 + rho / (2 * (1 - rho))));
        System.out.println(sb.toString().strip());

        double[] lat = {1, 1, 1, 1, 1, 1, 1, 1, 1, 100};
        double[] sorted = lat.clone();
        Arrays.sort(sorted);
        System.out.println(Arrays.stream(lat).average().orElse(0) + " " + (int) sorted[lat.length / 2] + " " + (int) sorted[(int) (lat.length * 0.9)]);
    }
}
