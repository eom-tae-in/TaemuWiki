package message;

import bike.reward.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.*;
import java.util.function.Function;

/** 이벤트를 하나씩 받아 보상하고, 어디까지 끝냈는지 Kafka에 적어요. */
public class RewardWorker {
    public enum Order { DB_먼저, 오프셋_먼저 }
    private final Consumer<String, String> kafka;
    private final RewardReader reader;
    private final Function<RewardEvent, ?> desk;
    private final TransactionTemplate tx;
    private final Crash crash;
    private final Order order;

    public RewardWorker(Consumer<String, String> kafka, RewardReader reader, Function<RewardEvent, ?> desk, TransactionTemplate tx, Crash crash, Order order) {
        this.kafka = kafka; this.reader = reader; this.desk = desk; this.tx = tx; this.crash = crash; this.order = order;
    }

    // #region once
    /** 한 번 가져와서 받은 것을 모두 처리해요. */
    public int pollOnce() {
        var records = kafka.poll(Duration.ofMillis(200));
        for (var r : records) {
            if (order == Order.오프셋_먼저) { commit(r); crash.at("오프셋_적고_DB_전"); }
            var event = reader.read(r.value());
            var told = tx.execute(status -> desk.apply(event));       // DB에 커밋해요
            System.out.printf("위치 %d의 %s: %s%n", r.offset(), event.eventId(), told);
            if (order == Order.DB_먼저) { crash.at("DB_커밋하고_오프셋_전"); commit(r); }
        }
        return records.count();
    }
    /** 다음에 읽을 자리를 적어요. */
    private void commit(ConsumerRecord<String, String> r) {
        kafka.commitSync(Map.of(new TopicPartition(r.topic(), r.partition()),
                new OffsetAndMetadata(r.offset() + 1)));
    }
    // #endregion
}
