package ch05;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.IsolationLevel;
import org.apache.kafka.common.TopicPartition;

/** 열린 트랜잭션이 하나 있을 때, 같은 파티션의 "끝"이 읽는 방법에 따라 달라요. */
public class Ends {
    public static void main(String[] args) throws Exception {
        String topic = topic("ends", 1);
        var tp = new TopicPartition(topic, 0);
        try (var p = producer(); var tx = producer("transactional.id", topic); var admin = admin()) {
            tx.initTransactions();
            // #region write
            for (int i = 0; i < 5; i++) send(p, topic, 0, "k", "일반 " + i);            // 0번에서 4번
            admin.deleteRecords(Map.of(tp, RecordsToDelete.beforeOffset(2))).all().get(); // 앞의 둘을 지워요
            tx.beginTransaction();
            tx.send(new ProducerRecord<>(topic, 0, "k", "아직 결정 안 됨")).get();       // 5번
            send(p, topic, 0, "k", "일반 6");
            send(p, topic, 0, "k", "일반 7");
            // #endregion
            show(admin, tp, "트랜잭션이 열려 있을 때");
            tx.commitTransaction();
            show(admin, tp, "Kafka 트랜잭션 커밋 뒤");
        }
    }

    static void show(Admin admin, TopicPartition tp, String when) throws Exception {
        say("[%s]", when);
        // #region ask
        long first = offset(admin, tp, OffsetSpec.earliest(), IsolationLevel.READ_UNCOMMITTED);
        long stable = offset(admin, tp, OffsetSpec.latest(), IsolationLevel.READ_COMMITTED);
        long high = offset(admin, tp, OffsetSpec.latest(), IsolationLevel.READ_UNCOMMITTED);
        // #endregion
        say("시작 위치 %d, 마지막 안정 위치 %d, 하이 워터마크 %d", first, stable, high);
        for (String level : List.of("read_committed", "read_uncommitted"))
            say("%-16s  읽은 번호 %s", level, all(tp.topic(), "isolation.level", level).stream().map(r -> r.offset()).toList());
    }

    static long offset(Admin admin, TopicPartition tp, OffsetSpec what, IsolationLevel level) throws Exception {
        return admin.listOffsets(Map.of(tp, what), new ListOffsetsOptions(level)).all().get(10, TimeUnit.SECONDS).get(tp).offset();
    }
}
