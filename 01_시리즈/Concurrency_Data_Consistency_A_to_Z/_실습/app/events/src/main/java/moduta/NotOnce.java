package moduta;

import static moduta.Db.must;

import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.*;

/** 프로듀서의 멱등성(enable.idempotence)은 어디까지 막아 줄까요? 기본으로 켜져 있어요. */
class NotOnce {
    public static void main(String[] args) throws Exception {
        var topic = Topic.fresh("once", 1); String body = new Reward("A", "E1", "R1", "RETURN", 200, 8).body();
        try (var p = Topic.producer()) {
            var a = p.send(new ProducerRecord<>(topic.name, "R1", body)).get(10, TimeUnit.SECONDS); var b = p.send(new ProducerRecord<>(topic.name, "R1", body)).get(10, TimeUnit.SECONDS);
            System.out.printf("앱이 같은 이벤트로 send를 두 번: 자리 %d번, %d번%n", a.offset(), b.offset());
        }
        try (var again = Topic.producer()) { System.out.printf("앱을 다시 켜고 또 보냄: 자리 %d번%n", again.send(new ProducerRecord<>(topic.name, "R1", body)).get(10, TimeUnit.SECONDS).offset()); }
        System.out.printf("토픽에 쌓인 것: %d건%n", topic.count()); must(topic.count() == 3, "세 건");
    }
}
