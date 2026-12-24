package ch16;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.common.TopicPartition;

/** 한 파티션만 멈췄다가 이어서 받아요. 멈춘 동안 놓친 것은 없어요. */
public class PauseOne {
    public static void main(String[] args) throws Exception {
        String topic = topic("pause", 2);
        var a = new TopicPartition(topic, 0); var b = new TopicPartition(topic, 1);
        try (var p = producer(); var c = consumer(null, "max.poll.records", 2)) {
            for (int i = 0; i < 6; i++) { send(p, topic, 0, "A", "A" + i); send(p, topic, 1, "B", "B" + i); }
            c.assign(List.of(a, b));
            var first = take(c, 2);
            var slow = new TopicPartition(topic, first.get(0).partition()); var other = slow.equals(a) ? b : a;
            say("첫 poll: %s", names(first));
            c.pause(List.of(slow));
            say("파티션 %d을 멈추고 1초: %s, 멈춘 쪽 position %d", slow.partition(), names(during(c, 1000)), c.position(slow));
            c.resume(List.of(slow));
            say("다시 받기: %s", names(during(c, 1000)));
            check(c.position(slow) == 6 && c.position(other) == 6, "빠뜨림");
        }
    }
    static List<String> names(List<org.apache.kafka.clients.consumer.ConsumerRecord<String, String>> rs) { return rs.stream().map(r -> r.value()).toList(); }
}
