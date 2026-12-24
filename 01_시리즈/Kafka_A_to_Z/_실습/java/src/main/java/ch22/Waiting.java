package ch22;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** D04: 열린 트랜잭션 뒤에 쓴 평범한 레코드가 언제 보이는지, 두 격리 수준으로 나란히 읽어요. */
public class Waiting {
    public static void main(String[] args) throws Exception { run("commit"); run("abort"); }

    static void run(String end) throws Exception {
        String topic = topic("waiting", 1); var tp = new TopicPartition(topic, 0);
        try (var tx = producer("transactional.id", topic); var plain = producer();
             var raw = consumer(null, "isolation.level", "read_uncommitted"); var safe = consumer(null, "isolation.level", "read_committed")) {
            for (var c : List.of(raw, safe)) c.assign(List.of(tp));
            say("%s", end.equals("commit") ? "트랜잭션을 확정하는 경우" : "트랜잭션을 취소하는 경우");
            // #region steps
            tx.initTransactions();
            tx.beginTransaction();
            tx.send(new ProducerRecord<>(topic, "A:R1", "T1")).get();       // 트랜잭션 안
            plain.send(new ProducerRecord<>(topic, "A:R2", "P2")).get();    // 트랜잭션과 상관없음
            // #endregion
            show("아직 열려 있음", raw, safe, tp);
            if (end.equals("commit")) tx.commitTransaction(); else tx.abortTransaction();
            await(10, "표시", () -> end(topic, 0) == 3);
            show(end.equals("commit") ? "확정한 뒤" : "취소한 뒤", raw, safe, tp);
        }
    }

    static void show(String when, KafkaConsumer<String, String> raw, KafkaConsumer<String, String> safe, TopicPartition tp) {
        var a = values(during(raw, 700)); var b = values(during(safe, 700));
        say("  %s → 모두 읽기 %s, 확정된 것만 %s", when, a, b);
        say("    끝 번호 %d, 확정된 것만 읽을 때의 끝 %d", raw.endOffsets(List.of(tp)).get(tp), safe.endOffsets(List.of(tp)).get(tp));
    }
    static List<String> values(List<ConsumerRecord<String, String>> l) { return l.stream().map(ConsumerRecord::value).toList(); }
}
