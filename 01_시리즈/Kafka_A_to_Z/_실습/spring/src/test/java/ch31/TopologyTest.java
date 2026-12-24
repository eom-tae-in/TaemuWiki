package ch31;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Properties;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.TopologyTestDriver;
import org.junit.jupiter.api.*;

/** 브로커 없이 스트림의 계산을 봐요. 파티션이 하나뿐인 세상이에요. */
class TopologyTest {
    // #region topology
    @Test void 반납에_손님_이름을_붙인다() {
        var config = new Properties();
        config.put("application.id", "test");
        config.put("bootstrap.servers", "none:0");                  // 붙지 않아요
        config.put("default.key.serde", Serdes.StringSerde.class);
        config.put("default.value.serde", Serdes.StringSerde.class);
        try (var driver = new TopologyTestDriver(Granting.join(), config)) {
            var s = new StringSerializer(); var d = new StringDeserializer();
            driver.createInputTopic("riders", s, s).pipeInput("U1", "민지");
            driver.createInputTopic("returns", s, s).pipeInput("U1", "R1");
            var out = driver.createOutputTopic("named", d, d);
            assertEquals("R1 민지", out.readValue());
        }
    }
    // #endregion
}
