package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.List;
import org.apache.kafka.clients.producer.*;

/** 최소 ISR이 2여도, ISR에 있는 느린 복제본까지 기다려요. acks=all의 답이 오기까지 걸린 시간을 재요. */
public class SlowestInIsr {
    public static void main(String[] args) throws Exception {
        String topic = placed("slowest", List.of(1, 2, 3), "min.insync.replicas=2"); onlyBroker(3, topic);
        try (var p = producer("acks", "all", "linger.ms", 0, "request.timeout.ms", 60_000); var w = new Watch(topic, 1, 2)) {
            for (int i = 0; i < 50; i++) send(p, topic, 0, "A:R1", "warm");
            say("세 대 모두 정상     %6.0f ms   ISR %s", ask(p, topic, "E1"), w.isr());
            cluster("pause", "3"); Thread.sleep(700);
            say("3번이 멈칫한 직후   %6.0f ms   ISR %s", ask(p, topic, "E2"), w.isr());
            say("3번이 빠진 뒤       %6.0f ms   ISR %s", ask(p, topic, "E3"), w.isr());
            cluster("resume", "3");
        }
    }
    // #region ask
    static double ask(Producer<String, String> p, String topic, String value)
            throws Exception {
        long t = System.nanoTime();
        p.send(new ProducerRecord<>(topic, 0, "A:R1", value)).get();
        return (System.nanoTime() - t) / 1e6;
    }
    // #endregion
}
