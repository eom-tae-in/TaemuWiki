package ch30;

import static lab.Lab.*;

import java.util.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.core.KafkaTemplate;

/** 서버 두 대가 같은 transaction-id-prefix를 쓰면 서로를 막아요. */
public class SamePrefix {
    @EnableAutoConfiguration
    static class App {
        final KafkaTemplate<String, String> kafka;
        App(KafkaTemplate<String, String> kafka) { this.kafka = kafka; }
    }

    public static void main(String[] args) throws Exception {
        show("서버 두 대가 같은 이름", "moduta-", "moduta-");
        show("서버마다 다른 이름", "moduta-1-", "moduta-2-");
    }

    static void show(String what, String first, String second) throws Exception {
        String topic = topic("prefix", 1); var tally = new TreeMap<String, Integer>();
        try (var a = start(first); var b = start(second)) {
            for (int i = 0; i < 20; i++) {
                var kafka = (i % 2 == 0 ? a : b).getBean(App.class).kafka;          // 두 서버가 번갈아 보내요
                int n = i;
                try {
                    // #region send
                    kafka.executeInTransaction(t -> t.send(topic, "A:R" + n, "E1,200"));
                    // #endregion
                    tally.merge("성공", 1, Integer::sum);
                } catch (Exception e) {
                    Throwable c = e; while (c.getCause() != null) c = c.getCause();
                    tally.merge(c.getClass().getSimpleName(), 1, Integer::sum);
                }
            }
        }
        say("%s%s%n  토픽에 확정된 것 %d건", wide(what, 26), tally, all(topic, "isolation.level", "read_committed").size());
    }
    static org.springframework.context.ConfigurableApplicationContext start(String prefix) {
        return new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run("--spring.kafka.producer.transaction-id-prefix=" + prefix);
    }
}
