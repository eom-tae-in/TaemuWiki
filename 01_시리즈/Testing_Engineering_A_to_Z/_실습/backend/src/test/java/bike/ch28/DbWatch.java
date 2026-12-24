package bike.ch28;

import bike.MySqlConfig;

import java.time.*;

/** 잠금을 기다리는 트랜잭션을 MySQL에게 물어요. 관리자 계정이 필요해요. */
class DbWatch {
    // #region watch
    /** 기다리는 쪽이 n개가 될 때까지 많아야 5초를 봐요. */
    static void untilWaiting(int n) throws Exception {
        var end = Instant.now().plusSeconds(5);
        while (Instant.now().isBefore(end)) {
            int waiting = MySqlConfig.root().sql("SELECT COUNT(*) FROM performance_schema.data_lock_waits")
                    .query(Integer.class).single();
            if (waiting == n) return;
            Thread.sleep(20);
        }
        throw new AssertionError("5초 안에 기다리는 트랜잭션이 " + n + "개가 되지 않음");
    }
    // #endregion
}
