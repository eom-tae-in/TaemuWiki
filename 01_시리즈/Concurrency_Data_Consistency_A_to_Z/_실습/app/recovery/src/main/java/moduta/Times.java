package moduta;

import java.util.*;

/** 걸린 시간(나노초)을 모아 백분위를 내요. */
class Times {
    final List<Long> all = Collections.synchronizedList(new ArrayList<>());
    void add(long nanos) { all.add(nanos); }
    // #region percentile
    /** p%가 이 시간 안에 끝났어요. 작은 순으로 줄 세워 그 자리의 값을 골라요. */
    double ms(double p) {
        var sorted = all.stream().sorted().toList();
        int rank = (int) Math.ceil(p / 100 * sorted.size());
        return sorted.get(Math.max(rank, 1) - 1) / 1e6;
    }
    // #endregion
    double average() { return all.stream().mapToLong(l -> l).average().orElse(0) / 1e6; }
    String told() { return String.format("p50 %.0f, p95 %.0f, 최대 %.0fms", ms(50), ms(95), ms(100)); }
}
