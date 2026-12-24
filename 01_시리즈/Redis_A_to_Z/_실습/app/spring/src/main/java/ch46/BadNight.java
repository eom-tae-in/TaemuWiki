package ch46;

import bike.reward.*;
import lab.*;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;

import static lab.Lab.*;

/** 하룻밤에 사고 셋. 소식이 지워지고, 옛 프로그램이 잔액에 또 더하고, 시험용 지급이 섞여요. 세 기록을 견줘 찾고 고쳐요. */
public class BadNight {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Night.fresh("rd46b", 1000, 100); var app = Night.service(lab.port, db)) {
            var ledger = app.getBean(RewardLedger.class); var stream = app.getBean(RewardStream.class); var sql = app.getBean(JdbcClient.class); var redis = lab.cmd();
            stream.open("A"); var rides = ledger.unpaid("A", Night.DAY, Night.DAY.plusDays(1), 2000); rides.forEach(stream::tell);
            for (int i = 0; i < 3; i++) stream.work("A", "w1", 100);
            stream.read("A", "w1", 30);                                              // 사고 1. w1이 30건을 받고 멈췄는데
            redis.xtrim(RewardStream.key("A"), 600);                                 //         보존 한도가 짧아 본문이 지워졌어요
            for (var r : rides.subList(400, 420)) sql.sql("INSERT INTO balance VALUES ('A', ?, 200) ON DUPLICATE KEY UPDATE points = points + 200").param(r.rider()).update();   // 사고 2. 옛 프로그램
            for (int i = 1; i <= 5; i++) ledger.pay(new RewardLedger.Ride("A", "TEST" + i, "U1"));                                                                            // 사고 3. 시험용 지급
            while (stream.work("A", "w2", 100) > 0) { }
            int took = stream.takeOver("A", "w2", Duration.ZERO); var left = redis.xpending(RewardStream.key("A"), RewardStream.GROUP);
            var g = lab.cli("XINFO", "GROUPS", RewardStream.key("A")).lines().toList();
            say("Streams만 보면: 안 읽은 것 %s건, 넘겨받은 것 %d건, 확인 안 된 것 %d건", g.get(g.indexOf("lag") + 1).isBlank() ? "0" : g.get(g.indexOf("lag") + 1), took, left.getCount());
            say("원본의 합만 보면: 반납 %s건, 원장 %s줄", db.one("SELECT COUNT(*) FROM ride"), db.one("SELECT COUNT(*) FROM reward"));
            look("견주기", ledger, db);
            for (int turn = 1; turn <= 2; turn++) {
                // #region repair
                int undone = 0, paid = 0;
                for (String ride : ledger.noSource("A")) if (ledger.undo("A", ride)) undone++;
                var from = Night.DAY.minusDays(2); var to = Night.DAY.plusDays(1);
                for (var ride : ledger.unpaid("A", from, to, 1000))
                    if (ledger.pay(ride)) paid++;
                int fixed = ledger.fixBalance("A");       // 원장을 고친 다음에 잔액을
                // #endregion
                say("보정 %d번째: 되돌린 지급 %d건, 새로 준 지급 %d건, 잔액을 고친 사람 %d명", turn, undone, paid, fixed);
            }
            look("다시 견주기", ledger, db); check("200000", db.one("SELECT SUM(points) FROM balance"), "1,000건 × 200점");
        }
    }
    static void look(String when, RewardLedger ledger, Db db) {
        var off = ledger.offBalance("A"); var none = ledger.noSource("A").stream().filter(r -> db.one("SELECT COUNT(*) FROM reward WHERE ride_id = ? AND rule_name = 'UNDO'", r).equals("0")).toList();
        say("%s: 못 준 것 %d건, 까닭 없는 것 %d건, 잔액 넘침 %d명(%+,d점), 합 %,d점", when, ledger.unpaid("A", Night.DAY.minusDays(2), Night.DAY.plusDays(1), 1000).size(), none.size(), off.size(), off.stream().mapToInt(s -> Integer.parseInt(s.split(" ")[1])).sum(), Integer.parseInt(db.one("SELECT SUM(points) FROM balance")));
    }
}
