package moduta;

import static moduta.Db.*;

import io.lettuce.core.*;
import java.nio.file.*;
import java.time.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 연습문제 24~27의 답을 실제로 확인해요. */
class Answers7 {
    public static void main(String[] args) throws Exception { coupons(); lockReview(); report(); fee(); }

    static void coupons() throws Exception {
        System.out.println("24. 쿠폰 10장, 서버 두 대에 요청 15개씩");
        AtomicInteger one = new AtomicInteger(10), two = new AtomicInteger(10); int given = 0;
        for (int i = 0; i < 15; i++) { if (one.getAndUpdate(n -> Math.max(n - 1, 0)) > 0) given++; if (two.getAndUpdate(n -> Math.max(n - 1, 0)) > 0) given++; }
        say("서버마다 메모리에서 세면: %d장 나감", given); must(given == 20, "두 배");
        Db.each(db -> {
            db.jdbc.sql("DROP TABLE IF EXISTS coupon").update(); db.jdbc.sql("CREATE TABLE coupon (coupon_id INTEGER PRIMARY KEY, left_count INTEGER NOT NULL CHECK (left_count >= 0))").update(); db.jdbc.sql("INSERT INTO coupon VALUES (1, 10)").update();
            int n = 0; for (int i = 0; i < 30; i++) n += db.jdbc.sql("UPDATE coupon SET left_count = left_count - 1 WHERE coupon_id = 1 AND left_count > 0").update();
            say("DB의 조건으로 세면: %d장 나감", n); must(n == 10, "열 장");
        });
    }
    static void lockReview() {
        System.out.println("25. 고치기 전의 락");
        try (var x = new RedisLock()) {
            String L = "lock:review"; x.redis.del(L);
            x.redis.setnx(L, "locked");                                    // 여기서 서버가 죽으면
            say("잡고 나서 기한을 걸기 전에 죽으면: 남은 시간 %d (−1은 기한 없음)", x.redis.pttl(L)); must(x.redis.pttl(L) == -1, "영원히");
            boolean mine = x.redis.setnx(L, "locked"); x.redis.del(L);     // 못 잡았는데 finally가 지움
            say("못 잡은 요청의 finally: 잡음 %s, 그런데 락은 %s", mine, x.owner(L));
            x.take(L, "A-1", 30_000); long left = x.redis.pttl(L);
            say("한 번에 잡으면: 기한 %s, 못 잡은 B가 놓기 %s, 락의 주인 %s", left > 0 ? "있음" : "없음", x.free(L, "B-1") ? "성공" : "실패", x.owner(L)); must(x.owner(L).equals("A-1"), "그대로");
            x.redis.del(L);
        }
    }
    static void report() throws Exception {
        System.out.println("26. 번호를 비교하지 못하는 파일 저장소");
        Path dir = Files.createTempDirectory("report");
        Files.writeString(dir.resolve("report.csv"), "B의 값"); Files.writeString(dir.resolve("report.csv"), "A의 값");
        say("같은 이름에 쓰면 늦은 A가: %s", Files.readString(dir.resolve("report.csv")));
        Db.each(db -> {
            db.jdbc.sql("DROP TABLE IF EXISTS report").update(); db.jdbc.sql("CREATE TABLE report (report_id VARCHAR(8) PRIMARY KEY, last_fence BIGINT NOT NULL, file_name VARCHAR(40) NOT NULL)").update(); db.jdbc.sql("INSERT INTO report VALUES ('R', 40, '-')").update();
            for (var w : new Object[][]{{42L, "B의 값"}, {41L, "A의 값"}}) {
                String name = "report-" + w[0] + ".csv"; Files.writeString(dir.resolve(name), (String) w[1]);
                // #region point
                int rows = db.jdbc.sql("""
                        UPDATE report SET file_name = ?, last_fence = ?
                        WHERE report_id = 'R' AND last_fence < ?
                        """).params(name, w[0], w[0]).update();
                // #endregion
                say("%s 올리고 가리키기: %d행", name, rows);
            }
            String now = db.jdbc.sql("SELECT file_name FROM report").query(String.class).single();
            say("손님이 보는 파일: %s, 내용 %s", now, Files.readString(dir.resolve(now))); must(now.equals("report-42.csv"), "새 파일");
        });
    }
    static void fee() {
        System.out.println("27. 30분 무료, 15분마다 300원");
        var rule = new FeeRule(2, Duration.ofMinutes(30), Duration.ofMinutes(15), 300); var start = FeeTable.at("13:20:10");
        for (String[] c : new String[][]{{"13:50:10", ""}, {"14:20:10", ""}, {"14:20:11", ""}, {"14:20:11", "14:05:10"}}) {
            int n = FeeKt.blocks(rule, start, c[1].isEmpty() ? null : FeeTable.at(c[1]), FeeTable.at(c[0]));
            say("판정 %s, 반납 %s: %d구간 %d원", c[0], c[1].isEmpty() ? "모름" : c[1], n, n * 300);
        }
    }
}
