package ch22;

import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 트랜잭션을 연 채로 프로듀서가 죽어요. 뒤의 레코드를 기다리는 사람이 얼마나 기다리는지 재요. */
public class LeftOpen {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            var tx = producer("transactional.id", args[0], "transaction.timeout.ms", Integer.parseInt(args[1]));
            tx.initTransactions(); tx.beginTransaction(); tx.send(new ProducerRecord<>(args[0], "A:R1", "T1")).get();
            Runtime.getRuntime().halt(137);
        }
        for (int timeout : new int[] {3000, 10000}) {
            String topic = topic("forgotten", 1); var tp = new TopicPartition(topic, 0);
            spawn(LeftOpen.class, topic, "" + timeout).waitFor();
            long t0 = System.nanoTime();
            try (var plain = producer(); var c = consumer(null, "isolation.level", "read_committed")) {
                send(plain, topic, 0, "A:R2", "P2"); c.assign(List.of(tp));
                var got = take(c, 1).get(0);
                say("transaction.timeout.ms %,d → 뒤의 레코드 %s가 %.0f초 만에 보임", timeout, got.value(), (System.nanoTime() - t0) / 1e9);
            }
        }
    }
}
