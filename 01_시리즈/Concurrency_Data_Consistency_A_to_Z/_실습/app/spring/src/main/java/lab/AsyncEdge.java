package lab;

import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 트랜잭션 안에서 다른 스레드에게 일을 맡기면 무엇이 보이고 무엇이 남는지 봐요. */
@Configuration @EnableAutoConfiguration @EnableAsync @Import({AsyncEdge.Rental.class, AsyncEdge.Notice.class})
public class AsyncEdge {
    static Lab lab; static String said;
    // #region async
    @Service
    static class Notice {
        final JdbcClient jdbc;
        Notice(JdbcClient jdbc) { this.jdbc = jdbc; }
        @Async
        CompletableFuture<Integer> send() {              // 다른 스레드, 다른 연결
            int visible = jdbc.sql("SELECT COUNT(*) FROM approval")
                    .query(Integer.class).single();
            said = lab.where();                                                     // 기록
            return CompletableFuture.completedFuture(visible);
        }
    }
    @Service
    static class Rental {
        final JdbcClient jdbc; final Notice notice;
        Rental(JdbcClient jdbc, Notice notice) {
            this.jdbc = jdbc; this.notice = notice;
        }
        @Transactional
        void approve() throws Exception {
            jdbc.sql("INSERT INTO approval VALUES"
                    + " ('A', 'R1', 'U1', 'APPROVE', 'k1', 'B17', 8)").update();
            Lab.say("승인하는 쪽: %s, 승인 %d건이 보임", lab.where(), lab.approvals());   // 기록
            int visible = notice.send().get(3, TimeUnit.SECONDS);
            Lab.say("알림 보내는 쪽: %s, 승인 %d건이 보임", said.replaceAll("^[^·]*", "다른 스레드 "), visible);   // 기록
            Lab.must(visible == 0, "아직 안 보여야 해요");                             // 기록
            throw new IllegalStateException("알림을 보낸 뒤 실패");
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        Lab.both(AsyncEdge.class, (app, l) -> {
            lab = l;
            Lab.outcome(() -> { app.getBean(Rental.class).approve(); return 0; });
            Lab.say("승인이 롤백된 뒤: 승인 %d건, 알림은 이미 나감", lab.approvals());
            Lab.must(lab.approvals() == 0, "롤백");
        });
    }
}
