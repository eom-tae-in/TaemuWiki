package ch34;

import lab.*;

import static lab.Lab.*;

/** 쓰고 바로 복제본에서 읽으면 몇 번이나 옛값이 나오나요? 세 가지 방법으로 줄여 봐요. */
public class ReadYourWrite {
    static final String KEY = "lab05:{A:B17}:version";
    static final int TIMES = 1_000;

    interface Read { String once(Pair two, long wrote); }
    static String run(Pair two, Read how) {
        int old = 0; long t = System.nanoTime();
        for (int i = 0; i < TIMES; i++) {
            long wrote = two.primary.incr(KEY);
            if (Long.parseLong(how.once(two, wrote)) < wrote) old++;
        }
        return String.format("옛값 %,5d번, 한 번에 %.2fms", old, (System.nanoTime() - t) / 1e6 / TIMES);
    }
    public static void main(String[] args) throws Exception {
        try (var two = new Pair(); var road = two.slowRoad(2_000)) {       // 복제본까지 가는 데 0.002초
            two.primary.set(KEY, "0"); two.primary.waitForReplication(1, 1000);
            say("쓰고 바로 복제본에서 읽기 %,d번", TIMES);
            say("   그냥 복제본에서:            %s", run(two, (p, v) -> p.replica.get(KEY)));
            // #region reads
            say("   WAIT 1로 기다린 뒤 복제본:  %s", run(two, (p, v) -> {
                p.primary.waitForReplication(1, 100); return p.replica.get(KEY); }));
            say("   옛것이면 주 노드로 다시:    %s", run(two, (p, v) -> {
                String seen = p.replica.get(KEY);
                return Long.parseLong(seen) >= v ? seen : p.primary.get(KEY); }));
            say("   주 노드에서:                %s", run(two, (p, v) -> p.primary.get(KEY)));
            // #endregion
        }
    }
}
