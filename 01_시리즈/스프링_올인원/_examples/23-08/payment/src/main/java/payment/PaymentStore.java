package payment;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import payment.Payment.Status;

@Repository
class PaymentStore {
    private static final String TODO = "((wanted = 'PAY' and status = 'REQUESTED') or (wanted = 'CANCEL' and status in ('REQUESTED', 'APPROVED')))";
    private final JdbcClient jdbc;
    private final Outbox outbox;
    private final TraceParent traces;

    PaymentStore(JdbcClient jdbc, Outbox outbox, TraceParent traces, MeterRegistry registry) {
        this.jdbc = jdbc;
        this.outbox = outbox;
        this.traces = traces;
        Gauge.builder("payment.lag", this::lag).baseUnit("seconds").description("가장 오래 못 끝낸 결제나 환불의 나이").register(registry);
    }

    void wantPaid(long orderId, long memberId, int amount) {
        jdbc.sql("insert into payment (order_id, member_id, amount, wanted, status, traceparent) values (?, ?, ?, 'PAY', 'REQUESTED', ?) on conflict do nothing")
                .params(orderId, memberId, amount, traces.current()).update();
    }

    /** 결제 요청보다 취소가 먼저 와도 줄을 남겨요. 뒤늦게 온 요청은 그 줄에 부딪혀요. */
    void wantCanceled(long orderId, long memberId, int amount) {
        jdbc.sql("""
                insert into payment (order_id, member_id, amount, wanted, status, traceparent) values (?, ?, ?, 'CANCEL', 'REQUESTED', ?)
                on conflict (order_id) do update set wanted = 'CANCEL', wanted_at = now(), next_try_at = now(), traceparent = excluded.traceparent""")
                .params(orderId, memberId, amount, traces.current()).update();
    }

    /** 할 일을 가져가며 "30초 뒤에 다시 봐요"라고 적어 둬요. 하다가 죽으면 30초 뒤에 누군가 이어서 해요. */
    List<Payment> claim(int limit) {
        return jdbc.sql("""
                update payment set attempts = attempts + 1, next_try_at = now() + interval '30 seconds'
                where order_id in (select order_id from payment where next_try_at <= now() and %s
                                   order by next_try_at limit ? for update skip locked)
                returning order_id, member_id, amount, wanted, status, reason, attempts, traceparent""".formatted(TODO))
                .param(limit).query(Payment.class).list();
    }

    /** 결과와 편지를 함께 적어요. 이미 끝난 줄이면 아무 일도 안 해요. */
    @Transactional
    void settle(Payment payment, Status result, String reason) {
        int changed = jdbc.sql("update payment set status = ?, reason = ?, next_try_at = now() where order_id = ? and status in ('REQUESTED', 'APPROVED') and status <> ?")
                .params(result.name(), reason, payment.orderId(), result.name()).update();
        if (changed == 1) {
            outbox.write(new PaymentEvent(result, payment.orderId(), payment.amount(), reason));
        }
    }

    void retryAfter(Payment payment, Duration delay) {
        jdbc.sql("update payment set next_try_at = now() + make_interval(secs => ?) where order_id = ?")
                .params((double) delay.toSeconds(), payment.orderId()).update();
    }

    Optional<Payment> find(long orderId, long memberId) {
        return jdbc.sql("select * from payment where order_id = ? and member_id = ?").params(orderId, memberId)
                .query(Payment.class).optional();
    }

    Optional<String> billingKey(long memberId) {
        return jdbc.sql("select billing_key from card where member_id = ?").param(memberId).query(String.class).optional();
    }

    void registerCard(long memberId, String billingKey) {
        jdbc.sql("insert into card values (?, ?) on conflict (member_id) do update set billing_key = excluded.billing_key")
                .params(memberId, billingKey).update();
    }

    private double lag() {
        return jdbc.sql("select coalesce(extract(epoch from now() - min(wanted_at)), 0) from payment where " + TODO).query(Double.class).single();
    }

    record PaymentEvent(Status type, long orderId, int amount, String reason) {
    }
}
