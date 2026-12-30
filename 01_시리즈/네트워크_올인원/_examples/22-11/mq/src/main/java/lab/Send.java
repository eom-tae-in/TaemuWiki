package lab;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** 0.02초마다 하나씩 200개를 보내요. 그사이 답이 막히면 다시 보내요.  Send 멱등|그냥 */
class Send {
    public static void main(String[] a) throws Exception {
        boolean safe = a[0].equals("멱등"); String topic = safe ? "send-safe" : "send-plain";
        try (var p = Deliver.producer(Map.of("enable.idempotence", safe, "request.timeout.ms", 1000, "delivery.timeout.ms", 20000))) {
            for (int i = 1; i <= 200; i++) { p.send(new ProducerRecord<>(topic, "" + i)); Thread.sleep(20); }
        }
        try (var in = Deliver.consumer("send-" + UUID.randomUUID(), "read_uncommitted")) {
            var tp = List.of(new TopicPartition(topic, 0)); in.assign(tp); in.seekToBeginning(tp); var got = new ArrayList<Integer>();
            for (int empty = 0; empty < 3; ) { var r = in.poll(Duration.ofMillis(500)); if (r.isEmpty()) empty++; r.forEach(x -> got.add(Integer.parseInt(x.value()))); }
            int back = 0; for (int i = 1; i < got.size(); i++) if (got.get(i) < got.get(i - 1)) back++;
            System.out.println(a[0] + ": Kafka에 " + got.size() + "개, 두 번 적힌 것 " + (got.size() - new HashSet<>(got).size()) + "개, 앞으로 되돌아간 곳 " + back + "곳");
        }
    }
}
