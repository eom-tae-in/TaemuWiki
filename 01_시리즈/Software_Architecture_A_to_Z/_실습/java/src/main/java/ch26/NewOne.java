package ch26;

import static kit.Kit.*;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.*;

/** 반납은 실패해도 "시도했다"는 기록은 남기고 싶어요. 전파 설정을 바꾸고, 한 요청이 연결을 몇 개 쓰는지 세요. */
public class NewOne {
    static int most;
    //#region audit
    public static class Audit {
        private final JdbcTemplate db;
        public Audit(JdbcTemplate db) { this.db = db; }

        @Transactional                                  // 바깥과 함께
        public void together() { write(); }

        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void apart() { write(); }                // 새로 하나 더

        private void write() {
            db.update("INSERT INTO note VALUES('시도')");
            count(db);                                                                  // 기록
        }
    }
    //#endregion
    public static class Returns {
        private final Audit audit; private final JdbcTemplate db;
        public Returns(Audit audit, JdbcTemplate db) { this.audit = audit; this.db = db; }
        @Transactional public void close(boolean apart) { db.update("INSERT INTO note VALUES('반납')"); if (apart) audit.apart(); else audit.together(); throw new IllegalStateException("반납 실패"); }
    }
    static void count(JdbcTemplate db) { most = Math.max(most, ((HikariDataSource) db.getDataSource()).getHikariPoolMXBean().getActiveConnections()); }

    public static void main(String[] args) {
        int[] w = {24, 12, 20}; row(w, "시도 기록을 쓰는 방법", "연결 상한", "한 요청이 쓴 연결", "반납 실패 뒤");
        for (int pool : new int[]{4, 1}) for (boolean apart : new boolean[]{false, true}) try (var c = Lab.open(pool, Audit.class, Returns.class)) {
            var r = c.getBean(Returns.class); var db = c.getBean(JdbcTemplate.class); most = 0; String got;
            try { r.close(apart); got = ""; } catch (Exception e) { got = e.getMessage().contains("반납 실패") ? "" : "연결을 못 얻음(1초)"; }
            row(w, apart ? "REQUIRES_NEW" : "REQUIRED (기본)", pool + "개", most == 0 ? "-" : most + "개", got.isEmpty() ? "시도 기록 " + Lab.left(db) + "줄" : got);
        }
    }
}
