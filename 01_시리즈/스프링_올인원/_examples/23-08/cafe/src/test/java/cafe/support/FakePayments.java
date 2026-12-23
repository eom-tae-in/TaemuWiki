package cafe.support;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.kafka.core.KafkaTemplate;

/** 결제 서비스인 척 답해요. 메시지의 모양이 두 서비스의 약속이에요. */
@TestComponent
public class FakePayments {
    private final KafkaTemplate<String, String> kafka;

    public FakePayments(KafkaTemplate<String, String> kafka) {
        this.kafka = kafka;
    }

    public void answers(String type, Long orderId, String reason) {
        String quoted = reason == null ? "null" : '"' + reason + '"';
        kafka.send("payments", orderId.toString(),
                "{\"type\":\"%s\",\"orderId\":%d,\"amount\":0,\"reason\":%s}".formatted(type, orderId, quoted)).join();
    }
}
