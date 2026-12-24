package ch11;

import static lab.Lab.*;

import java.util.concurrent.ExecutionException;
import lab.Proxy;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.config.ConfigException;

/** 세 가지 제한 시간이 각각 어디에서 끝나는지 재요. */
public class WhichTimeout {
    public static void main(String[] args) throws Exception {
        try (var proxy = new Proxy()) {
            proxy.produce = n -> Proxy.Do.DROP_REQUEST;           // 받기만 하고 대답하지 않아요
            measure(proxy, "토픽 안내를 못 받음", "lab06-nowhere", "max.block.ms", 700);
            measure(proxy, "브로커가 대답 안 함", topic("timeouts", 1), "request.timeout.ms", 500, "delivery.timeout.ms", 2200);
        }
        try { producer("request.timeout.ms", 5000, "delivery.timeout.ms", 3000); }
        catch (org.apache.kafka.common.KafkaException e) { say("앞뒤가 안 맞는 설정 → 시작 실패\n  %s", (e instanceof ConfigException ? e : e.getCause()).getMessage().replace("equal to or", "equal to or\n ")); }
    }

    static void measure(Proxy proxy, String name, String topic, Object... settings) throws Exception {
        proxy.seen.set(0);
        var config = new java.util.ArrayList<Object>(java.util.List.of("bootstrap.servers", Proxy.BS, "linger.ms", 0)); config.addAll(java.util.List.of(settings));
        try (var producer = producer(config.toArray())) {
            long t0 = System.nanoTime();
            var future = producer.send(new ProducerRecord<>(topic, "A:R1", "E1"));
            double back = (System.nanoTime() - t0) / 1e9;
            try { future.get(); } catch (ExecutionException e) {
                say("%s → send는 %.1f초, 결과는 %.1f초 만에. 요청을 보낸 횟수 %d", name, back, (System.nanoTime() - t0) / 1e9, proxy.seen.get());
                say("  %s", e.getCause().getMessage().replace(topic, "lab06-…"));
            }
        }
    }
}
