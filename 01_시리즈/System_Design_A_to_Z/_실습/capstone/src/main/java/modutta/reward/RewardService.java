package modutta.reward;

import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 정상 반납 하나에 200점을 한 번만 줘요. */
@Service
public class RewardService {
    static final int POINTS = 200, RULE = 1;
    private final JdbcClient db;
    RewardService(JdbcClient db) { this.db = db; }

    public enum Result { GRANTED, ALREADY_GRANTED, SEEN, CONFLICT }

    // #region grant
    @Transactional
    public Result onReturned(String tenant, UUID event, long ride, String user, String bodyHash) {
        int fresh = db.sql("INSERT INTO received_events(consumer, tenant_id, event_id, body_hash) VALUES ('reward', ?, ?, ?) ON CONFLICT DO NOTHING")
            .params(tenant, event, bodyHash).update();
        if (fresh == 0) {                                             // 같은 사건이 또 왔어요
            String old = db.sql("SELECT body_hash FROM received_events WHERE consumer = 'reward' AND tenant_id = ? AND event_id = ?")
                .params(tenant, event).query(String.class).single();
            if (old.equals(bodyHash)) return Result.SEEN;
            db.sql("INSERT INTO conflicts(tenant_id, event_id, detail) VALUES (?, ?, ?)").params(tenant, event, "내용이 바뀐 사건 R" + ride).update();
            return Result.CONFLICT;
        }
        int granted = db.sql("""
            INSERT INTO grants(tenant_id, reason, ride_id, user_id, points, rule_version)
            VALUES (?, 'RETURN', ?, ?, ?, ?) ON CONFLICT DO NOTHING""").params(tenant, ride, user, POINTS, RULE).update();
        if (granted == 0) return sameGrant(tenant, event, ride, user);  // 사건은 새것이지만 이미 준 대여예요
        db.sql("""
            INSERT INTO balances VALUES (?, ?, ?)
            ON CONFLICT (tenant_id, user_id) DO UPDATE SET points = balances.points + excluded.points""").params(tenant, user, POINTS).update();
        return Result.GRANTED;
    }
    // #endregion
    // #region same
    /** 이미 준 대여라도 받을 사람이 다르면 그냥 넘기지 않아요. */
    private Result sameGrant(String tenant, UUID event, long ride, String user) {
        String paidTo = db.sql("SELECT user_id FROM grants WHERE tenant_id = ? AND reason = 'RETURN' AND ride_id = ?")
            .params(tenant, ride).query(String.class).single();
        if (paidTo.equals(user)) return Result.ALREADY_GRANTED;
        db.sql("INSERT INTO conflicts(tenant_id, event_id, detail) VALUES (?, ?, ?)")
            .params(tenant, event, "R%d의 보상은 %s에게 줬는데 %s라고 해요".formatted(ride, paidTo, user)).update();
        return Result.CONFLICT;
    }
    // #endregion
}
