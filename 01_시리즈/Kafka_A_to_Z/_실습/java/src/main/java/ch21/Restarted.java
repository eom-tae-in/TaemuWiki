package ch21;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.*;

/** 멱등 프로듀서로 보낸 직후 "보냈음"을 적기 전에 죽어요. 다시 켠 프로세스는 같은 사건을 또 보내요. */
public class Restarted {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { send(args[0]); Runtime.getRuntime().halt(137); }      // "보냈음"을 적기 전에 죽었어요
        String topic = topic("restarted", 1);
        spawn(Restarted.class, topic).waitFor(); spawn(Restarted.class, topic).waitFor();
        try (var admin = admin()) {
            var tp = new org.apache.kafka.common.TopicPartition(topic, 0);
            var state = admin.describeProducers(List.of(tp)).partitionResult(tp).get(10, TimeUnit.SECONDS).activeProducers();
            var ids = state.stream().map(s -> s.producerId()).distinct().count();
            say("브로커가 기억하는 프로듀서 %d명, 저마다의 마지막 순번 %s", ids, state.stream().map(s -> s.lastSequence()).toList());
        }
        var got = all(topic);
        say("토픽에 저장된 줄 %d: %s", got.size(), got.stream().map(r -> r.offset() + "번 " + r.value()).toList());
        // #region dedupe
        var seen = new HashSet<String>();
        long fresh = got.stream().filter(r -> seen.add(r.value().split(",")[0])).count();   // 사건 ID
        // #endregion
        say("사건 ID로 세면 %d건", fresh);
    }

    static void send(String topic) throws Exception {
        // #region send
        try (var p = producer("enable.idempotence", "true")) {
            p.send(new ProducerRecord<>(topic, "A:R1", "E1,200")).get();
        }
        // #endregion
    }
}
