package ch08;

import static lab.Lab.*;

import java.util.concurrent.*;
import lab.Proxy;
import lab.Proxy.Do;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.errors.SerializationException;
import org.apache.kafka.common.serialization.*;

/** 실패가 나타나는 자리 다섯 가지. 마지막 둘은 앱에게 똑같이 보이지만 브로커의 상태가 달라요. */
public class FiveEndings {
    static Proxy proxy;
    public static void main(String[] args) throws Exception {
        proxy = new Proxy();
        Serializer<String> strict = (topic, value) -> {
            if (value.isBlank()) throw new SerializationException("반납 번호가 비었어요");
            return value.getBytes();
        };
        show("값을 바이트로 못 바꿈", strict, "", true, Do.PASS);
        show("너무 큼(2MB)", strict, "x".repeat(2_000_000), true, Do.PASS);
        show("토픽이 없음", strict, "E1", false, Do.PASS);
        show("요청이 브로커에 못 감", strict, "E1", true, Do.DROP_REQUEST);
        show("저장했는데 답이 안 옴", strict, "E1", true, Do.DROP_RESPONSE);
        proxy.close();
    }

    static void show(String name, Serializer<String> serializer, String value, boolean exists, Do what) throws Exception {
        String topic = exists ? topic("endings", 1) : "lab06-nowhere";
        proxy.produce = n -> what;
        var config = config("bootstrap.servers", Proxy.BS, "linger.ms", 0, "max.block.ms", 1000, "request.timeout.ms", 700, "delivery.timeout.ms", 1500);
        try (var producer = new KafkaProducer<>(config, new StringSerializer(), serializer)) {
            if (exists) producer.partitionsFor(topic);
            long t0 = System.nanoTime(); String where, why; long back = -1, known;
            try {
                var future = producer.send(new ProducerRecord<>(topic, "A:R1", value));
                back = since(t0);
                try { future.get(); where = "없음"; why = "성공"; }
                catch (ExecutionException e) { where = "Future"; why = e.getCause().getClass().getSimpleName(); }
            } catch (Exception e) { where = "send"; why = e.getClass().getSimpleName(); }
            known = since(t0);
            say("%s", name);
            say("  %s에서 %s, send %s, 결과를 안 때 %s, 저장된 줄 %s", where, why, back < 0 ? "못 돌아옴" : about(back), about(known), exists ? end(topic, 0) : "없음");
        }
    }
    static long since(long t0) { return (System.nanoTime() - t0) / 1_000_000; }
    static String about(long ms) { return ms < 100 ? "바로" : String.format("%.1f초", ms / 1000.0); }
}
