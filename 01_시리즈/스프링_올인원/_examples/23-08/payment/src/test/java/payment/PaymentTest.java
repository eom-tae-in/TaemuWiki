package payment;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;
import payment.CardCompany.Approval;
import payment.Payment.Status;
import payment.Payment.Wanted;

@SpringBootTest(properties = {"payment.worker-interval=50ms", "payment.outbox-interval=50ms", "management.server.port=0"})
@AutoConfigureMockMvc
@Import(Containers.class)
class PaymentTest {
    private static final AtomicLong sequence = new AtomicLong(1000);
    private static final Approval YES = new Approval(true, null);
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired PaymentStore payments;
    @Autowired JdbcClient jdbc;
    @Autowired MockMvcTester mvc;
    @Autowired TransactionTemplate transactions;
    @MockitoBean CardCompany cards;
    private final long orderId = sequence.incrementAndGet();
    private final long memberId = orderId;

    @BeforeEach
    void registerCard() {
        payments.registerCard(memberId, "key-" + memberId);
        given(cards.approve(anyLong(), any(), anyInt())).willReturn(YES);
    }

    @Test
    void 주문_소식이_두_번_와도_한_번만_결제하고_한_번만_알린다() {
        order("PLACED");
        order("PLACED");

        await().atMost(10, SECONDS).until(() -> status() == Status.APPROVED);
        order("PLACED");
        await().pollDelay(Duration.ofMillis(500)).until(() -> letters().size() == 1);
        verify(cards, times(1)).approve(orderId, "key-" + memberId, 4_500);
        assertThat(letters().getFirst()).contains("\"type\":\"APPROVED\"");
    }

    @Test
    void 답을_못_받으면_같은_주문_번호로_다시_묻는다() {
        given(cards.approve(orderId, "key-" + memberId, 4_500)).willThrow(new ResourceAccessException("시간 초과")).willReturn(YES);

        order("PLACED");

        await().atMost(10, SECONDS).until(() -> status() == Status.APPROVED);
        verify(cards, times(2)).approve(orderId, "key-" + memberId, 4_500);
        assertThat(letters()).hasSize(1);
    }

    @Test
    void 거절은_다시_묻지_않는다() {
        given(cards.approve(anyLong(), any(), anyInt())).willReturn(new Approval(false, "한도 초과"));

        order("PLACED");

        await().atMost(10, SECONDS).until(() -> status() == Status.DECLINED);
        assertThat(letters()).singleElement().asString().contains("DECLINED", "한도 초과");
        verify(cards, times(1)).approve(anyLong(), any(), anyInt());
    }

    @Test
    void 결제한_주문이_취소되면_돌려준다() {
        order("PLACED");
        await().atMost(10, SECONDS).until(() -> status() == Status.APPROVED);

        order("CANCELED");

        await().atMost(10, SECONDS).until(() -> status() == Status.CANCELED);
        verify(cards).cancel(orderId);
    }

    @Test
    void 됐는지_모르는_채_취소되면_카드사에도_취소를_남긴다() {
        given(cards.approve(anyLong(), any(), anyInt())).willThrow(new ResourceAccessException("시간 초과"));
        order("PLACED");
        await().atMost(10, SECONDS).untilAsserted(() -> verify(cards).approve(anyLong(), any(), anyInt()));

        order("CANCELED");

        await().atMost(10, SECONDS).until(() -> status() == Status.CANCELED);
        verify(cards).cancel(orderId);                                    // 돈이 나갔을 수도 있으니까요
    }

    @Test
    void 취소가_먼저_오면_뒤늦은_주문은_결제하지_않는다() {
        transactions.executeWithoutResult(tx -> {                         // 일꾼이 사이에 끼어들지 못하게요
            payments.wantCanceled(orderId, memberId, 4_500);
            payments.wantPaid(orderId, memberId, 4_500);
        });

        await().atMost(10, SECONDS).until(() -> status() == Status.CANCELED);
        verify(cards, never()).approve(anyLong(), any(), anyInt());
        verify(cards, never()).cancel(anyLong());                         // 부른 적이 없으니 취소할 것도 없어요
    }

    @Test
    void 두_일꾼이_같은_일을_끝내도_편지는_한_통이다() {
        order("PLACED");
        await().atMost(10, SECONDS).until(() -> status() == Status.APPROVED);
        Payment slow = new Payment(orderId, memberId, 4_500, Wanted.PAY, Status.REQUESTED, null, 1, null);

        payments.settle(slow, Status.APPROVED, null);                     // 30초를 넘겨 뒤늦게 돌아온 일꾼

        assertThat(letters()).hasSize(1);
    }

    @Test
    void 남의_결제는_없는_것처럼_보인다() {
        order("PLACED");
        await().atMost(10, SECONDS).until(() -> status() == Status.APPROVED);

        assertThat(mvc.get().uri("/api/payments/{id}", orderId).with(jwt().jwt(t -> t.subject("" + memberId))))
                .hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("APPROVED");
        assertThat(mvc.get().uri("/api/payments/{id}", orderId).with(jwt().jwt(t -> t.subject("1")))).hasStatus(404);
        assertThat(mvc.get().uri("/api/payments/{id}", orderId)).hasStatus(401);
    }

    /** 카페가 보내는 모양 그대로. 우리가 안 쓰는 칸도 들어 있어요. */
    private void order(String type) {
        kafka.send("orders", Long.toString(orderId), """
                {"eventId":"0b5ff1c5-7b43-4a55-9f0c-0a2f6d9b1f11","type":"%s","orderId":%d,"memberId":%d,"summary":"아메리카노",
                 "finalPrice":4500,"reason":null,"occurredAt":"2026-12-23T10:00:00Z"}""".formatted(type, orderId, memberId)).join();
    }

    private Status status() {
        return payments.find(orderId, memberId).map(Payment::status).orElse(null);
    }

    private List<String> letters() {
        return jdbc.sql("select payload from outbox where msg_key = ? order by id").param(Long.toString(orderId)).query(String.class).list();
    }
}
