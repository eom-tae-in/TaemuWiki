package payment;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** 지금 요청의 추적 번호를 글자로 꺼내요. 편지에 적어 두면 나중에 다른 스레드가 보내도 이어져요. */
@Component
class TraceParent {
    static final String HEADER = "traceparent";
    private final ObjectProvider<Tracer> tracer;
    private final ObjectProvider<Propagator> propagator;

    TraceParent(ObjectProvider<Tracer> tracer, ObjectProvider<Propagator> propagator) {
        this.tracer = tracer;
        this.propagator = propagator;
    }

    /** 추적을 켜지 않았거나 요청 밖이면 null이에요. */
    String current() {
        Tracer available = tracer.getIfAvailable();
        Span span = available == null ? null : available.currentSpan();
        if (span == null) {
            return null;
        }
        Map<String, String> carrier = new HashMap<>();
        propagator.getObject().inject(span.context(), carrier, Map::put);
        return carrier.get(HEADER);
    }

    /** 적어 둔 번호를 이어받아 일해요. 스레드가 몇 번 바뀌어도 손님의 주문 하나로 보여요. */
    void continueFrom(String traceparent, String name, Runnable work) {
        Tracer available = tracer.getIfAvailable();
        if (available == null || traceparent == null) {
            work.run();
            return;
        }
        Span span = propagator.getObject().extract(Map.of(HEADER, traceparent), Map::get).name(name).start();
        try (Tracer.SpanInScope scope = available.withSpan(span)) {
            work.run();
        } finally {
            span.end();
        }
    }
}
