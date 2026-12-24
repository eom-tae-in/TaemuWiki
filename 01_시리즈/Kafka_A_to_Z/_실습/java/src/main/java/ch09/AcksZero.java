package ch09;

import static lab.Lab.*;

import java.util.List;
import java.util.concurrent.ExecutionException;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 브로커가 받아 주지 않을 큰 레코드를 세 가지 acks로 보내요. 마지막은 복제본이 하나뿐인 토픽에 min.insync.replicas=2를 적은 경우예요. */
public class AcksZero {
    public static void main(String[] args) throws Exception {
        for (String acks : List.of("0", "1", "all"))
            say("acks=%-3s 너무 큰 레코드 → %s", acks, tell(acks, topic("small-only", 1, "max.message.bytes=500"), "x".repeat(2000)));
        say("acks=all 복제본 1개, min.insync.replicas=2 → %s", tell("all", topic("two-copies", 1, "min.insync.replicas=2"), "E1"));
    }

    static String tell(String acks, String topic, String value) throws Exception {
        try (var producer = producer("acks", acks, "retries", 0, "enable.idempotence", "false", "linger.ms", 0)) {
            String told;
            try { told = "성공(오프셋 " + producer.send(new ProducerRecord<>(topic, "A:R1", value)).get().offset() + ")"; }
            catch (ExecutionException e) { told = e.getCause().getClass().getSimpleName(); }
            Thread.sleep(300);
            return told + ", 저장 " + end(topic, 0) + "건";
        }
    }
}
