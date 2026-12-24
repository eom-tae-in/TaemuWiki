package ch17;

import lab.*;

import java.util.concurrent.*;

import static lab.Lab.*;

/** 자전거 300대를 조회와 변경이 뒤섞인 채 두드려요. 끝난 뒤 옛값이 남은 캐시가 몇 개인지 세요. */
public class Storm {
    static final int BIKES = 300;

    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd17s", 40)) {
            var bikes = new Bikes(db);
            say("%-24s %s", "방법", "원본보다 옛것이 남은 캐시");
            for (String way : new String[]{"고치고 지우기", "50ms 뒤 한 번 더 지우기", "버전을 견주기(guard)"}) {
                db.run("DELETE FROM bike");
                var sql = new StringBuilder("INSERT INTO bike VALUES ");
                for (int i = 0; i < BIKES; i++) sql.append(i > 0 ? "," : "").append("('A','R").append(i).append("','AVAILABLE',7)");
                db.run(sql.toString());
                try (var lab = Lab.redis(); var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                    var redis = lab.cmd(); var guard = new Guard(redis);
                    boolean versioned = way.contains("guard");
                    if (versioned) for (int i = 0; i < BIKES; i++) guard.seed("A", "R" + i, 7);
                    for (int i = 0; i < BIKES; i++) {
                        String bike = "R" + i, key = "lab05:{A:" + bike + "}:naive";
                        for (int r = 0; r < 3; r++) pool.submit(() -> {                       // 조회 셋
                            pause(rnd(30));
                            var s = bikes.read("A", bike);
                            pause(rnd(100));                                                   // 앱이 잠깐 멈춰요
                            if (versioned) guard.fill("A", bike, s); else redis.setex(key, 600, s.toString());
                        });
                        pool.submit(() -> {                                                   // 변경 하나
                            pause(rnd(60));
                            int v = bikes.flip("A", bike).version();
                            if (versioned) guard.advance("A", bike, v); else redis.del(key);
                            if (way.startsWith("50")) { pause(50); redis.del(key); }
                        });
                    }
                    pool.shutdown(); check(pool.awaitTermination(60, TimeUnit.SECONDS), "모두 끝남");
                    int old = 0;
                    for (int i = 0; i < BIKES; i++) {
                        String v = versioned ? guard.read("A", "R" + i) : redis.get("lab05:{A:R" + i + "}:naive");
                        if (v != null && v.startsWith("7:")) old++;
                    }
                    say("%-24s %d대 가운데 %d대", way, BIKES, old);
                    if (versioned) check(0, old, "옛값이 없어요");
                }
            }
        }
    }
    static long rnd(int ms) { return ThreadLocalRandom.current().nextLong(ms); }
}
