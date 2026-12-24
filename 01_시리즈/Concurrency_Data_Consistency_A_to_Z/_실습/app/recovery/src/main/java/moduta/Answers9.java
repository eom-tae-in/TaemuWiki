package moduta;

import static moduta.Db.*;

import java.util.*;

/** 연습문제 32~35의 답을 실제로 확인해요. */
class Answers9 {
    public static void main(String[] args) throws Exception {
        // 32. 결제사가 번호를 24시간만 기억해요
        try (var pay = new Outside("결제", true, true)) {
            var line = new Outside.Line(pay.url); line.send("P-3", 8); String soon = line.send("P-3", 8); int once = pay.effects.size();
            pay.seen.clear();                                                // 24시간이 지남
            String asked = line.find("P-3"); line.send("P-3", 8);
            System.out.printf("32. 30분 뒤 같은 번호로 또: %s, 결제 %d번. 26시간 뒤 물으면 %s, 같은 번호로 또 보내면 결제 %d번%n", soon, once, asked, pay.effects.size()); must(once == 1 && pay.effects.size() == 2, "기억이 지워지면 두 번");
        }
        // 33. DB에는 UTC로 저장. 한국의 5월 18일은 17일 15시부터 18일 15시 전까지예요
        Db.each(db -> {
            db.run("audit.sql"); db.jdbc.sql("DELETE FROM ride_return").update();
            db.jdbc.sql("INSERT INTO ride_return VALUES ('R1', '2026-05-17 23:30:00', '2026-05-17 23:30:00', 1000), ('R2', '2026-05-18 14:50:00', '2026-05-18 15:20:00', 2000), ('R3', '2026-05-18 15:10:00', '2026-05-18 15:10:00', 3000), ('R4', '2026-05-18 05:00:00', '2026-05-18 05:00:00', 4000)").update();
            String known = " AND received_at <= '2026-05-18 15:05:00'", korea = "returned_at >= '2026-05-17 15:00:00' AND returned_at < '2026-05-18 15:00:00'", utc = "returned_at >= '2026-05-18' AND returned_at < '2026-05-19'";
            say("33. 한국 날짜로 마감: %s, UTC 날짜 그대로 마감: %s", sum(db, korea + known), sum(db, utc + known));
            db.jdbc.sql("INSERT INTO day_change VALUES ('2026-05-18', 'R2', 2000, '늦게 도착'), ('2026-05-18', 'R4', -1000, '할인')").update();
            int change = db.jdbc.sql("SELECT SUM(points) FROM day_change").query(Integer.class).single(); say("33. 21일에 보는 18일: 마감 5,000원 + 바뀐 것 %,d원 = %,d원", change, 5000 + change); must(change == 1000, "1,000원");
        });
        // 34. 꺼지는 일을 모형에서 빼면
        for (var v : EveryOrderKt.getVersions().entrySet()) { var none = EveryOrderKt.search(v.getValue(), 0); var two = EveryOrderKt.search(v.getValue(), 2); System.out.printf("34. %s: 안 꺼지는 모형 %s, 두 번까지 꺼지는 모형 %s%n", v.getKey(), none.getPath() == null ? "반례 없음" : "반례 있음", two.getPath() == null ? "반례 없음" : "반례 있음"); }
        for (int n : new int[]{100, 3000, 10000}) System.out.printf("34. %,d번 모두 통과: 실패할 확률이 %.2f%% 아래라고 95%%쯤 믿을 수 있어요(3/n은 %.2f%%)%n", n, (1 - Math.pow(0.05, 1.0 / n)) * 100, 300.0 / n);
        // 35. 연결 10개, 한 건에 40ms
        int most = 10 * 1000 / 40, line = (300 - most) * 10; System.out.printf("35. 1초에 가장 많이 %d건. 200건이면 연결 %.0f개가 일하고, 300건이면 10초 뒤 %d건이 줄 서고 그때 온 손님은 %.0f초 기다려요. 기다림이 3초가 되는 것은 %d초 뒤예요%n", most, 200 * 0.04, line, line / (double) most, 3 * most / (300 - most));
        System.out.printf("35. 저마다 100번에 1번 느린 호출 10개를 부르는 화면은 100번에 %.1f번 느려요%n", (1 - Math.pow(0.99, 10)) * 100);
        var t = new Times(); for (long ms : new long[]{20, 21, 22, 23, 24, 25, 26, 27, 28, 2000}) t.add(ms * 1_000_000); System.out.printf("35. 열 건의 평균 %.0fms, p50 %.0fms, p90 %.0fms, 최대 %.0fms%n", t.average(), t.ms(50), t.ms(90), t.ms(100));
    }
    static String sum(Db db, String where) { return db.jdbc.sql("SELECT COUNT(*), SUM(points) FROM ride_return WHERE " + where).query((r, i) -> String.format("%d건 %,d원", r.getInt(1), r.getInt(2))).single(); }
}
