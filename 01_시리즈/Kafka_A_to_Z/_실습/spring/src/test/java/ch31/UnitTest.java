package ch31;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;
import org.junit.jupiter.api.*;

/** 브로커 없이, 코드의 계산과 "무엇을 보내려 했나"를 봐요. */
class UnitTest {
    // #region unit
    @Test void 세_시간_정각까지_200점() {
        assertEquals(200, Granting.points(180));
        assertEquals(0, Granting.points(181));
    }

    @Test void 지급_사건을_보낸다() {
        var producer = new MockProducer<String, Number>(true, null,
                new StringSerializer(), (topic, n) -> new byte[0]);   // 바이트로 바꾸지 않아요
        producer.send(Granting.grant("A:R1", 30));
        var sent = producer.history().get(0);
        assertEquals("granted", sent.topic());
        assertEquals(200, sent.value().intValue());
    }
    // #endregion
}
