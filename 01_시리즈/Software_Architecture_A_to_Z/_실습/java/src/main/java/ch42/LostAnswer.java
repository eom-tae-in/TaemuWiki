package ch42;

import static kit.Kit.*;

import kit.Proc;
import kit.Ride;
import remote.RentalSide;
import remote.RewardServer;

/** 따로 켜진 보상이 저장을 끝내고 답을 보내기 직전에 연결이 끊겨요. PostgreSQL과 진짜 프로세스. */
public class LostAnswer {
    public static void main(String[] args) throws Exception {
        try (var db = pg()) {
            RentalSide.tables(db); RewardServer.tables(db);
            try (var rewards = new Proc(RewardServer.class, 1)) {                 // 첫 답을 한 번 잃어요
                RentalSide.close(db, "A", "R1", "E1", "U1", Ride.BEFORE);
                int[] w = {24, 36, 10}; row(w, "한 일", "대여가 받은 답", "미확인", "보상 원장");
                for (String what : new String[]{"처음 보냄", "그대로 다시 보냄"}) {
                    String got = attempt(() -> RentalSide.deliverOne(db, rewards.port)); if (got.startsWith("실패")) got = "답 없음(지급됐는지 모름)";
                    row(w, what, got, RentalSide.waiting(db) + "건", one(db, "SELECT count(*) || '줄, ' || coalesce(sum(points), 0) || '점' FROM benefits.ledger"));
                }
            }
            db.setAutoCommit(true); sql(db, "DROP SCHEMA rides CASCADE", "DROP SCHEMA benefits CASCADE");
        }
    }
}
