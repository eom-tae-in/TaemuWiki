package ch26;

import static kit.Kit.*;
import static org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 두 줄을 쓰다가 가운데서 고장 나요. 어떻게 불렀는지에 따라 첫 줄이 남아요. */
public class SelfCall {
    static boolean active; static Object me;

    //#region self
    public static class Returns {
        private final JdbcTemplate db;
        public Returns(JdbcTemplate db) { this.db = db; }

        /** 앱이 부르는 입구. 안에서 자기 메서드를 불러요. */
        public void fromApp() { close(); }          // this.close()예요

        @Transactional
        public void close() {
            active = isActualTransactionActive(); me = this;                             // 기록
            db.update("INSERT INTO note VALUES('반납')");
            if (true) throw new IllegalStateException("서버 고장");
            db.update("INSERT INTO note VALUES('보낼 일')");
        }
    }
    //#endregion

    public static void main(String[] args) {
        try (var c = Lab.open(4, Returns.class)) {
            var r = c.getBean(Returns.class); var db = c.getBean(JdbcTemplate.class); int[] w = {34, 16};
            row(w, "부른 방법", "트랜잭션", "고장 뒤에 남은 줄");
            line(w, "밖에서 close()", db, r::close);
            line(w, "밖에서 fromApp(), 안에서 close()", db, r::fromApp);
            var tx = new TransactionTemplate(c.getBean(PlatformTransactionManager.class)); var plain = new Returns(db);
            line(w, "TransactionTemplate으로 감쌈", db, () -> tx.executeWithoutResult(s -> plain.close()));
say(""); say("스프링이 준 것  %s", "Returns" + " 앞에 선 대리(" + (org.springframework.aop.support.AopUtils.isCglibProxy(r) ? "CGLIB" : "JDK") + ")"); say("그 안의 this    %s", org.springframework.aop.support.AopUtils.isAopProxy(me) ? "대리" : "진짜 " + me.getClass().getSimpleName());
        }
    }
    static void line(int[] w, String how, JdbcTemplate db, Runnable work) { active = false; try { work.run(); } catch (IllegalStateException e) { /* 고장 */ } int n = Lab.left(db); row(w, how, active ? "있음" : "없음", n == 0 ? "0줄" : n + "줄 (반납만 남음)"); }
}
