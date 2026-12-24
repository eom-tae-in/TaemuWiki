package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;

/** 다시 보내기를 켠 기본 설정으로, 최소 ISR 3인 토픽에 한 대가 빠졌을 때 보내요. */
public class WithRetries {
    public static void main(String[] args) throws Exception {
        String topic = placed("strict", List.of(2, 3, 1), "min.insync.replicas=3");
        try (var p = producer()) { send(p, topic, 0, "A:R1", "E1"); }
        cluster("stop", "1"); await(30, "ISR 2", () -> isr(topic).size() == 2);
        go("retries=0", topic, "E2", "retries", 0, "enable.idempotence", "false");
        // #region limits
        go("기본 재시도, 한도 8초", topic, "E3", "request.timeout.ms", 3000, "delivery.timeout.ms", 8000);
        // #endregion
        var back = new Thread(() -> { try { Thread.sleep(4000); cluster("boot", "1"); } catch (Exception e) { throw new RuntimeException(e); } }); back.start();
        go("기본 재시도, 한도 2분. 4초 뒤 1번이 돌아옴", topic, "E4");
        back.join();
        say("토픽에 있는 것: %s", all(topic).stream().map(r -> r.value()).toList());
    }
    static void go(String what, String topic, String value, Object... settings) {
        long t = System.nanoTime(); String told; double tries = 0;
        try (var p = producer(settings)) {
            try { told = "성공, 오프셋 " + p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, 0, "A:R1", value)).get().offset(); } catch (Exception e) { told = why(e); }
            for (var m : p.metrics().values()) if (m.metricName().name().equals("record-retry-total") && m.metricName().group().equals("producer-metrics")) tries = (Double) m.metricValue();
        }
        say("[%s]%n  %s → %s (%.1f초, 다시 보낸 횟수 %.0f)", what, value, told, (System.nanoTime() - t) / 1e9, tries);
    }
}
