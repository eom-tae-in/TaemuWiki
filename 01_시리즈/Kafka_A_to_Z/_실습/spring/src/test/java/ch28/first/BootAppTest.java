package ch28.first;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.kafka.KafkaContainer;

/** 28장의 Boot 앱을 컨테이너 브로커에 붙여서 통째로 켜 봐요. */
// #region test
@SpringBootTest(classes = FirstApp.class)
@Testcontainers
class BootAppTest {
    @Container @ServiceConnection            // yml의 주소 대신 이 브로커를 써요
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.2.2");

    @Autowired FirstApp app;

    @Test void 보낸_반납을_리스너가_받는다() throws Exception {
        app.template.send(FirstApp.TOPIC, "A:R1", "E1,200").get(20, SECONDS);
        var got = FirstApp.got.get(20, SECONDS);      // 정한 시간까지만 기다려요
        assertTrue(got.startsWith("A:R1|E1,200"), got);
    }
}
// #endregion
