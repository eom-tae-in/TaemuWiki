package bike;

import io.github.resilience4j.bulkhead.*;
import io.github.resilience4j.circuitbreaker.*;
import java.time.Duration;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 도시마다 따로 두는 것 둘: 함께 기다릴 수 있는 자리(Bulkhead)와, 계속 실패하면 한동안 안 묻는 차단기(CircuitBreaker) */
@Component
class Town {
    static final Logger log = LoggerFactory.getLogger("ride");
    final BulkheadRegistry seats; final CircuitBreakerRegistry breakers; final boolean cut;
    Town(@Value("${city.seats}") int n, @Value("${city.breaker}") boolean cut) {
        this.cut = cut;
        seats = n == 0 ? null : BulkheadRegistry.of(BulkheadConfig.custom().maxConcurrentCalls(n).maxWaitDuration(Duration.ZERO).build());
        breakers = CircuitBreakerRegistry.of(CircuitBreakerConfig.custom()
            .slidingWindowSize(20).minimumNumberOfCalls(10).failureRateThreshold(50)      // 10번 넘게 보고, 절반이 실패하면
            .waitDurationInOpenState(Duration.ofSeconds(10))                              // 10초 동안 묻지 않아요
            .permittedNumberOfCallsInHalfOpenState(3).ignoreExceptions(BulkheadFullException.class).build());
        breakers.getEventPublisher().onEntryAdded(e -> e.getAddedEntry().getEventPublisher().onStateTransition(t -> log.info("{} {}", t.getCircuitBreakerName(), t.getStateTransition())));
    }
    /** 도시의 자리와 차단기를 지나서 물어요. 자리가 없거나 끊겨 있으면 바로 예외가 나요 */
    void ask(String town, Runnable call) {
        if (seats != null) call = Bulkhead.decorateRunnable(seats.bulkhead(town), call);
        if (cut) call = CircuitBreaker.decorateRunnable(breakers.circuitBreaker(town), call);
        call.run();
    }
    boolean guarded() { return seats != null || cut; }
}
