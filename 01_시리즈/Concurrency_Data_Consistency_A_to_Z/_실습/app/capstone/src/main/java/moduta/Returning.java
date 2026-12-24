package moduta;

import java.time.Instant;

/** 반납을 받아요. 마지막 정산, 반납 시각, 보낼 소식이 함께 남거나 함께 사라져요. */
class Returning {
    final Db db; final Charger charger; boolean settle = true; Runnable beforeCommit = () -> { };
    Returning(Db db) { this.db = db; charger = new Charger(db); }

    // #region returned
    /** 손님의 앱이 같은 반납을 몇 번 보내도 결과는 같아요. */
    void returned(String rideId, Instant at) {
        db.tx.executeWithoutResult(s -> {
            if (settle)                                                  // 기록
                charger.charge(rideId, at);      // 못 넣은 구간을 채우고
            charger.returned(rideId, at);        // 반납 시각과, 더 받은 것의 보정을
            saveNews(rideId);                    // 보낼 소식을. 이미 있으면 그대로
            beforeCommit.run();                                          // 기록
        });
    }
    // #endregion
    static Reward news(String rideId) { return new Reward("A", "RETURN-" + rideId, rideId, "RETURN", 200, 1); }
    private void saveNews(String rideId) {
        if (db.jdbc.sql("SELECT COUNT(*) FROM outbox WHERE ride_id = ?").param(rideId).query(Integer.class).single() > 0) return;
        db.jdbc.sql("INSERT INTO outbox (event_id, tenant_id, ride_id, version_no, body) VALUES (?, 'A', ?, 1, ?)").params("RETURN-" + rideId, rideId, news(rideId).body()).update();
    }
}
