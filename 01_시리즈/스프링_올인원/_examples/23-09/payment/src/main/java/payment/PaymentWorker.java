package payment;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import payment.CardCompany.Approval;
import payment.Payment.Status;
import payment.Payment.Wanted;

/** 바라는 상태와 지금 상태가 다른 결제를 찾아, 같아질 때까지 카드사를 불러요. */
@Component
class PaymentWorker {
    private static final Logger log = LoggerFactory.getLogger(PaymentWorker.class);
    private static final int BATCH = 50;
    private final PaymentStore payments;
    private final CardCompany cards;
    private final CircuitBreaker breaker;
    private final TraceParent traces;

    PaymentWorker(PaymentStore payments, CardCompany cards, CircuitBreakerRegistry breakers, TraceParent traces) {
        this.payments = payments;
        this.cards = cards;
        this.traces = traces;
        this.breaker = breakers.circuitBreaker("card");
        breaker.getEventPublisher().onStateTransition(e -> log.warn("카드사 회로 {}", e.getStateTransition()));
    }

    @Scheduled(fixedDelayString = "${payment.worker-interval}")
    void work() {
        while (breaker.getState() != CircuitBreaker.State.OPEN) {         // 카드사가 아프면 일을 꺼내지도 않아요
            List<Payment> todo = payments.claim(BATCH);
            try (ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor()) {
                todo.forEach(p -> workers.execute(() -> traces.continueFrom(p.traceparent(), "payment " + p.wanted(), () -> handle(p))));
            }                                                             // 모두 끝나야 다음 묶음
            if (todo.size() < BATCH) {
                return;
            }
        }
    }

    private void handle(Payment payment) {
        try {
            if (payment.wanted() == Wanted.PAY) {
                pay(payment);
            } else {
                cancel(payment);
            }
        } catch (RestClientException | CallNotPermittedException e) {     // 거절이 아니라 "모르겠음". 같은 번호로 다시 물어요
            Duration delay = Duration.ofSeconds(Math.min(60, 1L << Math.min(payment.attempts(), 6)));
            log.warn("{}번 결제를 {}초 뒤에 다시 해요: {}", payment.orderId(), delay.toSeconds(), e.getMessage());
            payments.retryAfter(payment, delay);
        }
    }

    private void pay(Payment payment) {
        String billingKey = payments.billingKey(payment.memberId()).orElse(null);
        if (billingKey == null) {
            payments.settle(payment, Status.DECLINED, "등록한 카드가 없어요");
            return;
        }
        Approval approval = breaker.executeSupplier(() -> cards.approve(payment.orderId(), billingKey, payment.amount()));
        payments.settle(payment, approval.approved() ? Status.APPROVED : Status.DECLINED, approval.reason());
    }

    private void cancel(Payment payment) {
        boolean neverAsked = payment.status() == Status.REQUESTED && payment.attempts() == 1;
        if (!neverAsked) {                                                // 한 번이라도 불렀다면 돈이 나갔을 수 있어요
            breaker.executeRunnable(() -> cards.cancel(payment.orderId()));
        }
        payments.settle(payment, Status.CANCELED, null);
    }
}
