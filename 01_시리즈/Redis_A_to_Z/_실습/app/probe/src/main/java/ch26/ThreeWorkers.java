package ch26;

import io.lettuce.core.*;
import lab.*;

import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 작업자 셋이 한 그룹으로 나눠 받아요. 같은 자전거의 순서도 지켜지나요? */
public class ThreeWorkers {
    static final String STREAM = "lab05:{A}:moves", GROUP = "map";

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.xgroupCreate(XReadArgs.StreamOffset.from(STREAM, "0-0"), GROUP, XGroupCreateArgs.Builder.mkstream());
            for (int v = 1; v <= 300; v++) for (int b = 0; b < 10; b++) redis.xadd(STREAM, Map.of("bike", "B" + b, "version", "" + v));

            var finished = new ConcurrentLinkedQueue<String>(); var share = new ConcurrentSkipListMap<String, Integer>();
            try (var pool = Executors.newFixedThreadPool(3)) {
                for (int w = 1; w <= 3; w++) {
                    String me = "w" + w; var mine = lab.connect().sync();
                    pool.submit(() -> {
                        while (true) {
                            var got = mine.xreadgroup(Consumer.from(GROUP, me), XReadArgs.Builder.count(5), XReadArgs.StreamOffset.lastConsumed(STREAM));
                            if (got.isEmpty()) return null;
                            for (var m : got) {
                                if (ThreadLocalRandom.current().nextInt(20) == 0) pause(3);       // 가끔 느린 일이 있어요
                                finished.add(m.getBody().get("bike") + " " + m.getBody().get("version"));
                                mine.xack(STREAM, GROUP, m.getId()); share.merge(me, 1, Integer::sum);
                            }
                        }
                    });
                }
            }
            int back = 0; var last = new HashMap<String, Integer>();
            for (String f : finished) { var p = f.split(" "); int v = Integer.parseInt(p[1]); if (v < last.getOrDefault(p[0], 0)) back++; else last.put(p[0], v); }
            say("3,000건을 나눈 몫: %s, 겹쳐 받은 것 %d건", share, finished.size() - new HashSet<>(finished).size());
            say("같은 자전거인데 새 버전 다음에 옛 버전을 끝낸 것: %d건", back);
            check(3000, finished.size(), "모두 한 번씩"); check(back > 0, "순서가 뒤집혀요");

            // #region split
            int lane = Math.floorMod("B7".hashCode(), 3);                     // 자전거마다 늘 같은 줄로
            redis.xadd("lab05:{A}:moves:" + lane, Map.of("bike", "B7", "version", "301"));
            // #endregion
            say("자전거 번호로 줄을 나누면 B7은 늘 %d번 줄이에요", lane);
        }
    }
}
