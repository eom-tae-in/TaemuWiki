package cafe.outbox;

import cafe.common.ExternalEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 사건을 편지함에 적어요. 주문이 되돌려지면 편지도 함께 사라져요. */
@Component
public class Outbox {
    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final TraceParent traces;

    public Outbox(JdbcClient jdbc, JsonMapper json, TraceParent traces) {
        this.jdbc = jdbc;
        this.json = json;
        this.traces = traces;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void write(ExternalEvent event) {
        jdbc.sql("insert into outbox (event_id, topic, msg_key, payload, traceparent) values (?, ?, ?, ?, ?)")
                .params(event.eventId(), event.topic(), event.key(), json.writeValueAsString(event), traces.current()).update();
    }
}
