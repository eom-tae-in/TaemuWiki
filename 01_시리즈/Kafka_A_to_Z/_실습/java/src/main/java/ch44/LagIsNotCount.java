package ch44;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.Watch;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 밀린 양은 번호의 차이예요. 남은 일의 수와 언제 같고 언제 다른지 봐요. */
public class LagIsNotCount {
    static void row(String what, long lag, long left) { say("%s%s%d", wide(what, 41), wide(lag, 10), left); }

    /** 위치 0을 저장해 두고, 그룹 밖에서 본 밀린 양과 실제로 읽히는 건수를 견줘요. */
    static void fromZero(String what, String topic, String isolation) throws Exception {
        String group = group("lag");
        try (var admin = admin(); var watch = new Watch()) {
            admin.alterConsumerGroupOffsets(group, Map.of(new TopicPartition(topic, 0), new OffsetAndMetadata(0))).all().get(10, TimeUnit.SECONDS);
            long lag = watch.look(group, topic).get(0).lag();
            try (var c = consumer(group, "isolation.level", isolation)) { c.subscribe(List.of(topic)); row(what, lag, during(c, 4000).size()); }
        }
    }

    public static void main(String[] args) throws Exception {
        say("%s%s%s", wide("무엇이 들어 있나", 41), wide("밀린 양", 10), "실제로 남은 일");
        String plain = topic("plain", 1);
        try (var p = producer()) { for (int i = 1; i <= 12; i++) send(p, plain, 0, "A:R" + i, "E" + i); }
        fromZero("보통 토픽에 12건", plain, "read_committed");

        String each = topic("each", 1), one = topic("one", 1), aborted = topic("aborted", 1), open = topic("open", 1);
        try (var p = producer("transactional.id", group("tx"), "transaction.timeout.ms", 60000)) {
            p.initTransactions();
            for (int i = 1; i <= 6; i++) { p.beginTransaction(); send(p, each, 0, "A:R" + i, "E" + i); p.commitTransaction(); }
            fromZero("트랜잭션 하나에 한 건씩 6건", each, "read_committed");
            for (int t = 0; t < 2; t++) { p.beginTransaction(); for (int i = 1; i <= 5; i++) send(p, aborted, 0, "A:R" + i, "취소"); p.abortTransaction(); }
            fromZero("취소된 트랜잭션만 (5건씩 두 번)", aborted, "read_committed");
            p.beginTransaction(); send(p, open, 0, "A:R1", "아직 확정 전");
            try (var other = producer()) { for (int i = 2; i <= 12; i++) send(other, open, 0, "A:R" + i, "E" + i); }
            fromZero("맨 앞에 안 끝난 트랜잭션 (12건)", open, "read_committed");
            p.abortTransaction();
        }

        String compacted = topic("compacted", 1, "cleanup.policy=compact", "segment.ms=1000", "min.cleanable.dirty.ratio=0.01", "max.compaction.lag.ms=1000");
        try (var p = producer()) {
            for (int i = 1; i <= 299; i++) p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(compacted, 0, "A:B" + i % 3, "상태 " + i));
            p.flush(); Thread.sleep(1500); send(p, compacted, 0, "A:B9", "새 조각을 열어요");
        }
        await(40, "압축", () -> all(compacted).size() <= 4);
        fromZero("키마다 마지막만 남긴 토픽 (300건 보냄)", compacted, "read_committed");

        // 받자마자 저장하고 앱의 큐에 넣는 소비자
        String queued = topic("queued", 1), group = group("queue"); var queue = new ArrayDeque<ConsumerRecord<String, String>>();
        try (var p = producer()) { for (int i = 1; i <= 12; i++) send(p, queued, 0, "A:R" + i, "E" + i); }
        try (var c = consumer(group); var watch = new Watch()) {
            c.subscribe(List.of(queued)); queue.addAll(take(c, 12)); c.commitSync();
            row("받자마자 저장하고 큐에 넣은 12건", watch.look(group, queued).get(0).lag(), queue.size());
        }
    }
}
