package lab;

import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 같은 메서드를 밖에서 부를 때와, 같은 객체 안에서 부를 때 트랜잭션이 열리는지 봐요. */
@Configuration @EnableAutoConfiguration @Import(SelfCall.RentalService.class)
public class SelfCall {
    // #region service
    @Service
    static class RentalService {
        final JdbcClient jdbc;
        RentalService(JdbcClient jdbc) { this.jdbc = jdbc; }

        void approveFromApp(String bike) {     // @Transactional이 없어요
            approve(bike);                     // this.approve(...)와 같아요
        }

        @Transactional
        void approve(String bike) {
            seen = TransactionSynchronizationManager.isActualTransactionActive();   // 기록
            jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8"
                    + " WHERE tenant_id = 'A' AND bike_id = ?").param(bike).update();
            throw new IllegalStateException("승인을 넣기 전에 실패");
        }
        boolean seen;                                                               // 기록
        boolean seen() { return seen; }                                             // 기록
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        Lab.both(SelfCall.class, (app, lab) -> {
            var service = app.getBean(RentalService.class);
            Lab.say("주입받은 객체: %s", service.getClass().getSimpleName().replaceAll("\\$\\$.*", "\\$\\$SpringCGLIB\\$\\$…"));
            Lab.outcome(() -> { service.approve("B17"); return 0; });
            Lab.say("밖에서 approve 호출:         트랜잭션 %s, 실패한 뒤 자전거 %s", service.seen() ? "있음" : "없음", lab.bike("B17"));
            Lab.must(lab.bike("B17").equals("사용 가능·7"), "밖에서 부르면 되돌려져야 해요");
            Lab.outcome(() -> { service.approveFromApp("B17"); return 0; });
            Lab.say("approveFromApp을 거쳐 호출:  트랜잭션 %s, 실패한 뒤 자전거 %s", service.seen() ? "있음" : "없음", lab.bike("B17"));
            Lab.must(lab.bike("B17").equals("사용 불가·8"), "안에서 부르면 남아야 해요");
        });
    }
}
