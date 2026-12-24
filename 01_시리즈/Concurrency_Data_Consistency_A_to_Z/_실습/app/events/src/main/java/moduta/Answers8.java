package moduta;

import static moduta.Db.*;

import java.util.*;

/** 연습문제 28~31의 답을 실제로 확인해요. */
class Answers8 {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            // 28. 옛 이벤트를 다시 보내기(같은 번호)와 새 이벤트(새 번호)
            db.run("event.sql"); var x = new Rewards(db); var e1 = new Reward("A", "E1", "R1", "RETURN", 200, 8);
            x.accept(e1); say("28. 같은 이벤트를 다시 발행: %s, 새 번호로 다시 만든 것: %s, 잔액 %,d", x.accept(e1), x.accept(new Reward("A", "E1-new", "R1", "RETURN", 200, 8)), x.balance());
            // 29. 취소는 원래 지급에 기댄 반대 기록
            db.jdbc.sql("DELETE FROM receipt").update();                     // 수신 기록의 보존 기간이 지남
            var cancel = new Reward("A", "E5", "R1", "RETURN_CANCEL", -200, 9);
            say("29. 취소: %s, 취소를 또: %s, 잔액 %,d", x.accept(cancel), x.accept(cancel), x.balance());
            say("29. 취소를 원래 규칙 이름(RETURN)으로 보내면: %s, 잔액 %,d", x.accept(new Reward("A", "E6", "R1", "RETURN", -200, 9)), x.balance());
            say("29. 수신 기록을 지운 뒤 아주 늦게 온 E1: %s, 잔액 %,d", x.accept(e1), x.balance()); must(x.balance() == 1000, "그대로");
            // 30. 번호가 원래 건너뛰는 구독
            db.run("order.sql"); var w = new Wallets(db); w.change(8, 100); w.change(11, -30);
            say("30. 8번과 11번만 오는 구독: %s, 기다리는 것 %d개", w.now(), w.waiting());
            db.run("order.sql"); int have = 7; for (int[] e : new int[][]{{7, 8, 100}, {8, 11, -30}}) if (e[0] == have) { db.jdbc.sql("UPDATE wallet SET balance = balance + ?, version_no = ? WHERE rider_id = 'U1' AND version_no = ?").params(e[2], e[1], e[0]).update(); have = e[1]; }
            say("30. 앞 번호를 함께 실으면(7→8, 8→11): %s", w.now());
            int gap = db.jdbc.sql("UPDATE wallet SET balance = balance + ?, version_no = ? WHERE rider_id = 'U1' AND version_no = ?").params(20, 17, 14).update();
            say("30. 11→14가 빠진 채 14→17이 오면: %d행, %s", gap, w.now()); must(gap == 0, "알아채야 해요");
        });
        // 31. 가격 캐시: 지우기만 / 번호를 견주기
        try (var x = new RedisLock()) {
            var c = new BikeCache(new Db("postgres"), x); c.key = "price:A"; x.redis.del(c.key);
            boolean first = c.saveIfNewer(5, "1500", 60), late = c.saveIfNewer(4, "1000", 60);
            System.out.printf("31. 5번 가격 1,500원 %s, 늦게 온 4번 1,000원 %s, 캐시 %s%n", first ? "들어감" : "막힘", late ? "들어감" : "막힘", x.redis.get(c.key)); must(!late, "막아야 해요"); x.redis.del(c.key);
            // 화면에서 본 가격의 번호를 함께 보내면 원본이 견줘요
            var db = new Db("postgres"); db.jdbc.sql("DROP TABLE IF EXISTS price").update(); db.jdbc.sql("CREATE TABLE price (area VARCHAR(8) PRIMARY KEY, won INTEGER NOT NULL, version_no INTEGER NOT NULL)").update(); db.jdbc.sql("INSERT INTO price VALUES ('A', 1500, 5)").update();
            for (int seen : new int[]{4, 5}) System.out.printf("31. 가격 %d번을 보고 누름: 원본과 %s%n", seen, db.jdbc.sql("SELECT COUNT(*) FROM price WHERE area = 'A' AND version_no = ?").param(seen).query(Integer.class).single() == 1 ? "같음, 진행" : "다름, 새 가격을 보여 주고 다시 물어요");
            db.jdbc.sql("DROP TABLE price").update();
        }
    }
}
