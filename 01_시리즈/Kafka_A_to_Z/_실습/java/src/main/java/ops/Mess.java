package ops;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 장애 대응서의 읽기 명령을 쳐 볼 어질러진 클러스터. 보상 그룹은 1번에서 멈췄고, 트랜잭션 하나가 안 끝났어요. */
public class Mess {
    public static void main(String[] args) throws Exception {
        String returns = exact("lab06-ops-returns", 3, "retention.ms=604800000"), points = exact("lab06-ops-points", 1); exact("lab06-ops-returns-dlt", 1);
        try (var p = producer(); var admin = admin()) {
            for (int i = 0; i < 60; i++) p.send(new ProducerRecord<>(returns, i % 3, System.currentTimeMillis() - (60 - i) * 60_000L, (i % 5 == 0 ? "B" : "A") + ":R" + i, "{\"eventId\":\"E" + i + "\"}"));
            p.send(new ProducerRecord<>("lab06-ops-returns-dlt", "A:R3", "{\"eventId\":\"E3\"}")); p.flush();
            var at = Map.of(new TopicPartition(returns, 0), new OffsetAndMetadata(20), new TopicPartition(returns, 1), new OffsetAndMetadata(7), new TopicPartition(returns, 2), new OffsetAndMetadata(20));
            admin.alterConsumerGroupOffsets("lab06-ops-rewards", at).all().get(10, TimeUnit.SECONDS);
        }
        var open = producer("transactional.id", "points-relay", "transaction.timeout.ms", 600_000);
        open.initTransactions(); open.beginTransaction(); open.send(new ProducerRecord<>(points, "A:R1", "200")); open.flush();
        System.out.flush(); Runtime.getRuntime().halt(0);                    // 끝내지 않고 죽어요
    }
}
