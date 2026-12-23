package payment;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import payment.PaymentStore.PaymentEvent;
import tools.jackson.databind.json.JsonMapper;

/** 결제 결과를 편지함에 적어요. 결과와 한 트랜잭션이라 둘 중 하나만 남는 일이 없어요. */
@Component
class Outbox {
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final TraceParent traces;

    Outbox(JdbcClient jdbc, JsonMapper json, TraceParent traces) {
        this.jdbc = jdbc;
        this.json = json;
        this.traces = traces;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void write(PaymentEvent event) {
        jdbc.sql("insert into outbox (topic, msg_key, payload, traceparent) values ('payments', ?, ?, ?)")
                .params(Long.toString(event.orderId()), json.writeValueAsString(event), traces.current()).update();
    }
}
