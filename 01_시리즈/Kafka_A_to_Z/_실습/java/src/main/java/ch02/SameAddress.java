package ch02;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.NewTopic;

/** 토픽을 지우고 같은 이름으로 다시 만들면 '토픽, 파티션, 오프셋'이 다른 사건을 가리켜요. */
public class SameAddress {
    public static void main(String[] args) throws Exception {
        String topic = topic("address", 1);
        var byAddress = new HashSet<String>();              // 물리 위치로 거르는 소비자
        var byEvent = new HashSet<String>();                // 사건 ID로 거르는 소비자
        for (String event : List.of("E1", "E7")) {
            if (event.equals("E7")) recreate(topic);
            try (var producer = producer(); var consumer = consumer(null)) {
                send(producer, topic, 0, event.equals("E1") ? "A:R1" : "A:R7", event + ",200");
                consumer.assign(List.of(new org.apache.kafka.common.TopicPartition(topic, 0)));
                var r = take(consumer, 1).getFirst();
                // #region dedupe
                String address = topic + ":" + r.partition() + ":" + r.offset();
                String eventId = r.key().split(":")[0] + ":" + r.value().split(",")[0];     // 지역과 사건 ID
                boolean newAddress = byAddress.add(address), newEvent = byEvent.add(eventId);
                // #endregion
                say("%s  위치 (토픽, %d, %d)  위치로 거르면: %s  사건 ID로 거르면: %s", r.value(), r.partition(), r.offset(),
                        newAddress ? "처리" : "이미 했다며 버림", newEvent ? "처리" : "버림");
            }
        }
    }

    static void recreate(String topic) throws Exception {
        try (var admin = admin()) {
            var before = admin.describeTopics(List.of(topic)).allTopicNames().get(10, TimeUnit.SECONDS).get(topic).topicId();
            admin.deleteTopics(List.of(topic)).all().get(10, TimeUnit.SECONDS);
            for (int i = 0; ; i++) {
                try { admin.createTopics(List.of(new NewTopic(topic, 1, (short) 1))).all().get(10, TimeUnit.SECONDS); break; }
                catch (ExecutionException stillThere) { if (i > 50) throw stillThere; Thread.sleep(100); }
            }
            Thread.sleep(500);
            var after = admin.describeTopics(List.of(topic)).allTopicNames().get(10, TimeUnit.SECONDS).get(topic).topicId();
            say("-- 같은 이름으로 다시 만듦. 토픽 ID가 %s", before.equals(after) ? "같음" : "달라짐");
        }
    }
}
