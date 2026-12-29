package ch44;

import static lab.Lab.*;
import java.util.*;

/** 서버 셋의 p99를 합치는 세 방법. 한 대만 느릴 때 평균은 무엇을 숨길까요? */
public class Merge {
    // #region edges
    static final double[] EDGES = {10, 25, 50, 100, 300, 500, 1000, 2000};      // 칸의 오른쪽 끝(ms)

    static long[] count(List<Double> ms) {                  // 각 칸 "이하"가 몇 건인지 세요
        var n = new long[EDGES.length + 1];
        for (double v : ms) for (int i = 0; i <= EDGES.length; i++)
            if (i == EDGES.length || v <= EDGES[i]) n[i]++;
        return n;
    }
    static long[] add(List<long[]> all) {                   // 서버끼리는 칸마다 더하면 돼요
        var sum = new long[EDGES.length + 1];
        for (var n : all) for (int i = 0; i < n.length; i++) sum[i] += n[i];
        return sum;
    }
    // #endregion
    // #region guess
    static double guess(long[] n, double p) {               // 칸 안에는 고르게 퍼졌다고 쳐요
        double rank = p * n[EDGES.length];
        int i = 0; while (n[i] < rank) i++;
        double left = i == 0 ? 0 : EDGES[i - 1];
        long before = i == 0 ? 0 : n[i - 1];
        return left + (EDGES[i] - left) * (rank - before) / (n[i] - before);
    }
    // #endregion

    public static void main(String[] a) {
        var dice = new Random(44);
        var servers = List.of(sample(dice, 20_000, 18, 0.5), sample(dice, 20_000, 18, 0.5), sample(dice, 5_000, 180, 0.7));
        var all = new ArrayList<Double>(); servers.forEach(all::addAll);
        say("서버   요청     p99"); int i = 1;
        for (var s : servers) say("  %d  %,6d  %5.0fms", i++, s.size(), percentile(s, 99));
        double wrong = servers.stream().mapToDouble(s -> percentile(s, 99)).average().orElseThrow();
        double weighted = servers.stream().mapToDouble(s -> percentile(s, 99) * s.size()).sum() / all.size();
        say("%np99를 그냥 평균         %5.0fms", wrong);
        say("요청 수로 무게를 준 평균  %5.0fms", weighted);
        say("모든 요청으로 다시 셈     %5.0fms   <- 진짜", percentile(all, 99));
        var sum = add(servers.stream().map(Merge::count).toList());
        int at = 0; while (sum[at] < 0.99 * sum[EDGES.length]) at++;
        say("칸을 더해서 짐작         %5.0fms   (확실한 것은 %.0f~%.0fms라는 것뿐)", guess(sum, 0.99), EDGES[at - 1], EDGES[at]);
        long good = all.stream().filter(v -> v <= 300).count();
        say("%n300ms 이하의 비율: 칸으로 %.2f%%, 모든 요청으로 %.2f%%", 100.0 * sum[4] / sum[8], 100.0 * good / all.size());
    }
    static List<Double> sample(Random dice, int n, double middle, double spread) {
        var out = new ArrayList<Double>(); for (int i = 0; i < n; i++) out.add(middle * Math.exp(dice.nextGaussian() * spread)); return out;
    }
}
