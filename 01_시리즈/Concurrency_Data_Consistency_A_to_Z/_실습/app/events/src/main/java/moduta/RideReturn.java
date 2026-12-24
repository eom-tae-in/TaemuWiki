package moduta;

import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.event.*;

/** 반납을 한 번 하고, 정한 자리에서 프로세스가 진짜로 꺼지는 작은 스프링 앱. 28장에서 다른 프로세스로 띄워요. */
@Configuration @EnableTransactionManagement
class RideReturn {
    static Topic topic; static String stopAt;
    static void stop(String here) { if (here.equals(stopAt)) { System.out.println("꺼짐 " + here); System.out.flush(); Runtime.getRuntime().halt(1); } }

    // #region early
    @Transactional
    public void sendFirst(String rideId) throws Exception {
        returned(rideId);
        topic.send(rideId, reward(rideId).body());       // 아직 커밋 전
        stop("커밋 직전");                                               // 기록
    }
    // #endregion

    // #region late
    @Transactional
    public void sendAfter(String rideId) {
        returned(rideId);
        events.publishEvent(reward(rideId));             // 커밋한 뒤에 들려요
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    void onCommitted(Reward e) throws Exception {
        stop("커밋 직후");                                               // 기록
        topic.send(e.rideId(), e.body());
    }
    // #endregion

    // #region outbox
    @Transactional
    public void writeOutbox(String rideId) {
        returned(rideId);
        var e = reward(rideId);
        jdbc.sql("""
                INSERT INTO outbox
                    (event_id, tenant_id, ride_id, version_no, body)
                VALUES (?, ?, ?, ?, ?)
                """).params(e.eventId(), e.tenant(), rideId, e.version(), e.body())
                .update();                               // 보내지 않고 적기만
    }
    // #endregion

    private final JdbcClient jdbc; private final ApplicationEventPublisher events;
    RideReturn(JdbcClient jdbc, ApplicationEventPublisher events) { this.jdbc = jdbc; this.events = events; }
    private void returned(String rideId) {
        if (jdbc.sql("UPDATE ride SET ride_state = 'RETURNED', version_no = version_no + 1 WHERE tenant_id = 'A' AND ride_id = ? AND ride_state = 'RIDING'").param(rideId).update() != 1) throw new IllegalStateException("이미 반납했어요");
    }
    private Reward reward(String rideId) { return new Reward("A", UUID.randomUUID().toString(), rideId, "RETURN", 200, 8); }

    static Db db;
    @Configuration static class Beans {
        @Bean JdbcClient jdbc() { return db.jdbc; }
        @Bean PlatformTransactionManager manager() { return db.tx.getTransactionManager(); }
        @Bean static TransactionalEventListenerFactory listeners() { return new TransactionalEventListenerFactory(); }
    }
    /** args: DB, 토픽, 방법(first|after|outbox), 꺼질 자리 */
    public static void main(String[] args) throws Exception {
        db = new Db(args[0]); topic = new Topic(args[1]); stopAt = args[3];
        try (var c = new AnnotationConfigApplicationContext(Beans.class, RideReturn.class)) {
            var r = c.getBean(RideReturn.class);
            switch (args[2]) { case "first" -> r.sendFirst("R1"); case "after" -> r.sendAfter("R1"); default -> { r.writeOutbox("R1"); stop("커밋 직후"); } }
        }
        System.out.println("끝"); System.exit(0);
    }
}
