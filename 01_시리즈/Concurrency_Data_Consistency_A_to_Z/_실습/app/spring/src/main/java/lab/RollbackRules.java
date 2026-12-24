package lab;

import java.io.IOException;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 자전거를 바꾼 뒤 실패해요. 어떤 실패가 되돌려지고 어떤 실패가 남는지 봐요. */
@Configuration @EnableAutoConfiguration @Import({RollbackRules.Rental.class, RollbackRules.Points.class})
public class RollbackRules {
    @Service
    static class Points {
        // #region inner
        @Transactional
        void add() { throw new IllegalStateException("마일리지 적립 실패"); }
        // #endregion
    }
    @Service
    static class Rental {
        final JdbcClient jdbc; final Points points;
        Rental(JdbcClient jdbc, Points points) {
            this.jdbc = jdbc; this.points = points;
        }
        void hold() {
            jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();
        }
        // #region rules
        @Transactional
        void unchecked() { hold(); throw new IllegalStateException("장치 오류"); }

        @Transactional
        void checked() throws IOException { hold(); throw new IOException("장치 오류"); }

        @Transactional(rollbackFor = Exception.class)
        void checkedButTold() throws IOException {
            hold(); throw new IOException("장치 오류");
        }

        @Transactional
        void swallowed() {
            hold();
            try { throw new IllegalStateException("장치 오류"); }
            catch (IllegalStateException e) { /* 로그만 남기고 계속 */ }
        }
        // #endregion
        // #region joined
        @Transactional
        void innerFailed() {
            hold();
            try { points.add(); }              // 같은 트랜잭션에 함께 들어가요
            catch (IllegalStateException e) { /* 마일리지는 없어도 되니까 계속 */ }
        }
        // #endregion
    }

    interface Call { void run() throws Exception; }
    public static void main(String[] args) throws Exception {
        Lab.both(RollbackRules.class, (app, lab) -> {
            var r = app.getBean(Rental.class);
            check(lab, "RuntimeException을 던짐", "사용 가능·7", r::unchecked);
            check(lab, "IOException을 던짐", "사용 불가·8", r::checked);
            check(lab, "IOException + rollbackFor", "사용 가능·7", r::checkedButTold);
            check(lab, "잡아서 삼킴", "사용 불가·8", r::swallowed);
            check(lab, "안쪽 실패를 밖에서 삼킴", "사용 가능·7", r::innerFailed);
        });
    }
    static void check(Lab lab, String name, String expected, Call call) throws Exception {
        lab.reset("schema.sql");
        String result = Lab.outcome(() -> { call.run(); return 0; });
        Lab.say("%-26s 호출한 쪽이 받은 것: %-28s 자전거 %s", name, result, lab.bike("B17"));
        Lab.must(lab.bike("B17").equals(expected), name);
    }
}
