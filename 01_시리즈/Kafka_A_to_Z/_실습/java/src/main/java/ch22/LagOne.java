package ch22;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 트랜잭션의 표시도 번호를 하나 차지해요. 다음 위치를 무엇으로 계산하느냐에 따라 밀린 양이 1로 남아요. */
public class LagOne {
    public static void main(String[] args) throws Exception {
        String topic = topic("lag-one", 1); var tp = new TopicPartition(topic, 0);
        try (var tx = producer("transactional.id", topic)) {
            tx.initTransactions(); tx.beginTransaction();
            for (int i = 0; i < 3; i++) tx.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i));
            tx.commitTransaction();
        }
        await(10, "표시", () -> end(topic, 0) == 4);
        for (String how : List.of("마지막 오프셋 + 1", "nextOffsets()")) {
            String group = group("lag-one");
            try (var c = consumer(group, "isolation.level", "read_committed")) {
                c.assign(List.of(tp));
                var batch = c.poll(Duration.ofSeconds(5));
                // #region next
                var last = batch.records(tp).get(batch.count() - 1);
                var plusOne = Map.of(tp, new OffsetAndMetadata(last.offset() + 1));
                c.commitSync(how.startsWith("next") ? batch.nextOffsets() : plusOne);
                // #endregion
                say("%s로 저장 → 받은 것 %d건, 저장한 위치 %d, 밀린 양 %d", how, batch.count(), saved(group, topic, 0), end(topic, 0) - saved(group, topic, 0));
            }
        }
    }
}
