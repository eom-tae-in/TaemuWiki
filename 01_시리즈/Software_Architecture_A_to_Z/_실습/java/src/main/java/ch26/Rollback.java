package ch26;

import static kit.Kit.*;

import java.io.IOException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Transactional;

/** 한 줄을 쓴 뒤 예외를 던져요. 예외의 종류와 설정에 따라 줄이 남거나 사라져요. */
public class Rollback {
    //#region kinds
    public static class Returns {
        private final JdbcTemplate db;
        public Returns(JdbcTemplate db) { this.db = db; }
        void write() { db.update("INSERT INTO note VALUES('반납')"); }

        @Transactional
        public void unchecked() { write(); throw new IllegalStateException(); }

        @Transactional
        public void checked() throws IOException {
            write(); throw new IOException();
        }

        @Transactional(rollbackFor = Exception.class)
        public void checkedWithRule() throws IOException {
            write(); throw new IOException();
        }
    }
    //#endregion
    public static class Outer {
        private final Returns returns; private final JdbcTemplate db;
        public Outer(Returns returns, JdbcTemplate db) { this.returns = returns; this.db = db; }
        //#region swallow
        /** 안쪽의 실패를 삼키고 계속하려 해요. 둘은 같은 트랜잭션이에요. */
        @Transactional
        public void swallow() {
            db.update("INSERT INTO note VALUES('바깥')");
            try { returns.unchecked(); }
            catch (IllegalStateException e) { /* 괜찮겠지 */ }
        }
        //#endregion
    }
    interface Work { void run() throws Exception; }

    public static void main(String[] args) {
        try (var c = Lab.open(4, Returns.class, Outer.class)) {
            var r = c.getBean(Returns.class); var o = c.getBean(Outer.class); var db = c.getBean(JdbcTemplate.class); int[] w = {36, 28};
            row(w, "던진 것", "부른 쪽이 받은 것", "남은 줄");
            line(w, "RuntimeException 계열", db, r::unchecked); line(w, "IOException", db, r::checked); line(w, "IOException + rollbackFor", db, r::checkedWithRule); line(w, "안쪽 실패를 바깥이 삼킴", db, o::swallow);
        }
    }
    static void line(int[] w, String what, JdbcTemplate db, Work work) { String got = "없음"; try { work.run(); } catch (Exception e) { got = e.getClass().getSimpleName(); } row(w, what, got, Lab.left(db) + "줄"); }
}
