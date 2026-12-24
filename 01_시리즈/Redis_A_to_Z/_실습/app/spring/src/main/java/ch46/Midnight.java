package ch46;

import bike.reward.*;
import lab.*;

import java.util.List;

import static lab.Lab.*;

/** 연습문제 46: 23시 59분 59초에 반납했는데 서버가 0시 0분 2초에 적었어요. 0시 0분 1초에 돈 정산은 이 반납을 봤을까요? */
public class Midnight {
    public static void main(String[] args) throws Exception {
        try (var db = Night.fresh("rd46m", 10, 10); var app = Night.service(1, db)) {
            var job = app.getBean(SettleJob.class); var ledger = app.getBean(RewardLedger.class);
            say("0시 0분 1초, 23일 정산: %d건 지급", job.run("A", Night.DAY, "s1"));
            db.run("INSERT INTO ride VALUES ('A', 'T99999', 'U1', '2026-12-23 23:59:59')");   // 늦게 도착한 반납
            say("0시 0분 2초, 23일의 반납 T99999가 이제 적혔어요");
            say("다음 날, 24일 정산: %d건 지급", job.run("A", Night.DAY.plusDays(1), "s1"));
            say("23일 정산을 다시: %d건 지급. 이미 끝났다고 적혀 있어요", job.run("A", Night.DAY, "s1"));
            List<RewardLedger.Ride> late = ledger.unpaid("A", Night.DAY.minusDays(2), Night.DAY.plusDays(1), 100);
            say("지난 사흘을 견주면 빠진 것: %s", late.stream().map(RewardLedger.Ride::id).toList());
            late.forEach(ledger::pay); say("지급한 뒤 빠진 것: %s, %s", ledger.unpaid("A", Night.DAY.minusDays(2), Night.DAY.plusDays(1), 100), Night.sums(db));
        }
    }
}
