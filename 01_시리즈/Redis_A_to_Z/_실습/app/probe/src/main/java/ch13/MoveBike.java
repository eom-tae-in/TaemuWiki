package ch13;

import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.TransactionResult;
import lab.Db;
import lab.Lab;

import static lab.Lab.*;

/** 자전거 한 대를 S1에서 S2로 옮겨요. S2의 값이 깨져 있을 때 Redis의 MULTI와 MySQL의 트랜잭션을 견줘요. */
public class MoveBike {
    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis()) {
            var redis = lab.cmd();
            redis.set("lab05:{A}:S1", "2"); redis.set("lab05:{A}:S2", "고장");
            // #region exec
            redis.multi();
            redis.decr("lab05:{A}:S1");
            redis.incr("lab05:{A}:S2");
            TransactionResult result = redis.exec();       // 여기서는 예외가 나지 않아요
            // #endregion
            say("Redis: 취소됨=%s, 답 %d개", result.wasDiscarded(), result.size());
            for (Object one : result) say("   %s", one instanceof RedisCommandExecutionException e ? "오류 " + e.getMessage() : one);
            say("   S1=%s, S2=%s  → 한 대가 사라졌어요", redis.get("lab05:{A}:S1"), redis.get("lab05:{A}:S2"));
            check("1", redis.get("lab05:{A}:S1"), "앞의 변경이 남아요");
        }
        try (var db = Db.mysql("rd13", 2)) {
            db.run("CREATE TABLE station (id VARCHAR(8) PRIMARY KEY, left_cnt INT NOT NULL, CHECK (left_cnt BETWEEN 0 AND 15));\nINSERT INTO station VALUES ('S1',2),('S2',15)");
            try (var c = db.source.getConnection()) {
                c.setAutoCommit(false);
                try {
                    Db.update(c, "UPDATE station SET left_cnt = left_cnt - 1 WHERE id = 'S1'");
                    Db.update(c, "UPDATE station SET left_cnt = left_cnt + 1 WHERE id = 'S2'");
                    c.commit();
                } catch (java.sql.SQLException e) { say("MySQL: 둘째 변경이 실패 (%s)", e.getMessage()); c.rollback(); }
            }
            say("   %s  → 롤백해서 처음 그대로예요", db.rows("SELECT CONCAT(id,'=',left_cnt) FROM station ORDER BY id"));
            check("2", db.one("SELECT left_cnt FROM station WHERE id='S1'"), "롤백");
        }
    }
}
