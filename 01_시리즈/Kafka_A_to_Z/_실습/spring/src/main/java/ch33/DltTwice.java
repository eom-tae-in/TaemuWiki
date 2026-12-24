package ch33;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** 격리 토픽에는 들어갔는데, 원래 토픽의 위치를 저장하기 전에 죽어요. */
public class DltTwice {
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) { if (r.value().equals("R2")) throw new IllegalStateException("늘 실패해요"); }
    }
    /** 격리 토픽의 답을 받은 바로 뒤에 프로세스를 끝내요. */
    static class DiesAfterSend extends DeadLetterPublishingRecoverer {
        DiesAfterSend(KafkaOperations<?, ?> kafka) { super(kafka); }
        @Override public void accept(ConsumerRecord<?, ?> r, org.apache.kafka.clients.consumer.Consumer<?, ?> c, Exception e) {
            super.accept(r, c, e);
            if (System.getProperty("die") != null) Runtime.getRuntime().halt(137);
        }
    }
    static class Plain extends App {
        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) { return new DefaultErrorHandler(new DiesAfterSend(kafka), new FixedBackOff(0, 0)); }
    }
    static class InTx extends App {
        // #region tx
        @Bean AfterRollbackProcessor<Object, Object> afterRollback(
                KafkaTemplate<Object, Object> kafka) {
            return new DefaultAfterRollbackProcessor<>(new DiesAfterSend(kafka),
                    new FixedBackOff(0, 0),
                    kafka,      // 새 트랜잭션에서 격리하고
                    true);      // 원래 토픽의 위치도 그 트랜잭션에 넣어요
        }
        // #endregion
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args); return; }
        for (String way : List.of("plain", "tx")) {
            String topic = topic("twice", 1), group = group("twice"); exact(topic + "-dlt", 1);
            try (var p = producer()) { for (String v : List.of("R1", "R2", "R3")) send(p, topic, 0, "A:" + v, v); }
            say("[%s]", way.equals("plain") ? "격리와 위치 저장을 따로" : "격리와 위치 저장을 Kafka 트랜잭션 하나로");
            for (String step : List.of("die", "ok")) {
                var child = spawn(DltTwice.class, way, topic, group, step); child.waitFor();
                say("  %s 저장된 위치 %s, 격리 토픽 %s", wide(step.equals("die") ? "격리한 뒤 죽음" : "다시 켬", 16), saved(group, topic, 0),
                        all(topic + "-dlt", "isolation.level", "read_committed").stream().map(ConsumerRecord::value).toList());
            }
        }
        System.exit(0);
    }
    static void app(String[] a) throws Exception {
        if (a[3].equals("die")) System.setProperty("die", "yes");
        var settings = new ArrayList<>(List.of("--topic=" + a[1], "--group=" + a[2], "--spring.kafka.consumer.properties.session.timeout.ms=6000", "--spring.kafka.consumer.isolation-level=read_committed"));
        if (a[0].equals("tx")) settings.addAll(List.of("--spring.kafka.producer.transaction-id-prefix=" + a[2] + "-", "--spring.kafka.producer.properties.transaction.timeout.ms=5000"));
        try (var app = new SpringApplicationBuilder(a[0].equals("tx") ? InTx.class : Plain.class).properties("logging.level.root=off").run(settings.toArray(String[]::new))) {
            await(40, "끝까지", () -> { var s = saved(a[2], a[1], 0); return s != null && s >= 3; });
        }
        System.exit(0);
    }
}
