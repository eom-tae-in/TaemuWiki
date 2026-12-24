package ch19;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import lab.Ledger;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** C06: 101번만 늦게 끝날 때 어디까지 저장해도 되는지 계산하고, 진짜 그룹을 다시 켜서 확인해요. */
public class OutOfOrder {
    public static void main(String[] args) throws Exception {
        String topic = topic("order", 1); var tp = new TopicPartition(topic, 0);
        try (var p = producer("linger.ms", 5)) { for (int i = 0; i < 104; i++) p.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i)); }

        var tracker = new Tracker();
        for (long o = 100; o < 104; o++) tracker.received(o);
        say("받은 것 100, 101, 102, 103");
        for (long o : new long[] {100, 103, 102, 101}) say("  %d 끝남 → 저장해도 되는 다음 위치 %d", o, tracker.finished(o));

        restart(tp, "가장 큰 번호로 저장", 104);
        restart(tp, "이어서 끝난 데까지 저장", 101);
        gaps();
    }

    /** 100, 102, 103은 지급했고 101은 못 끝낸 채 꺼졌어요. next를 저장하고 다시 켜요. */
    static void restart(TopicPartition tp, String how, long next) throws Exception {
        String group = group("order");
        try (var ledger = new Ledger(true)) {
            for (long o : new long[] {100, 103, 102}) ledger.pay("A:R" + o, "처음");
            try (var c = consumer(group)) { c.assign(List.of(tp)); c.commitSync(Map.of(tp, new OffsetAndMetadata(next))); }
            var again = new ArrayList<Long>(); int blocked = 0;
            try (var c = consumer(group)) {
                c.assign(List.of(tp));
                for (var r : during(c, 1000)) { again.add(r.offset()); if (!ledger.pay(r.key(), "다시")) blocked++; }
            }
            say("%s(%d) → 다시 받은 것 %s%n  이미 지급해서 막힌 것 %d건, 지급된 대여 %d건", how, next, again, blocked, ledger.rows().size());
        }
    }

    /** 오프셋이 이어지지 않는 토픽. 취소된 트랜잭션의 레코드와 표시가 101, 102번을 차지해요. */
    static void gaps() throws Exception {
        String topic = topic("gap", 1); var tp = new TopicPartition(topic, 0); String group = group("gap");
        try (var plain = producer("linger.ms", 5); var tx = producer("transactional.id", topic)) {
            for (int i = 0; i <= 100; i++) plain.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i)); plain.flush();
            tx.initTransactions(); tx.beginTransaction(); tx.send(new ProducerRecord<>(topic, "A:R101", "취소될 것")).get(); tx.abortTransaction();
            await(10, "취소 표시", () -> end(topic, 0) == 103);
            send(plain, topic, 0, "A:R103", "E103");
        }
        try (var c = consumer(group, "isolation.level", "read_committed")) {
            c.assign(List.of(tp)); c.seek(tp, 100);
            var tracker = new Tracker(); var batch = c.poll(Duration.ofSeconds(5));
            for (var r : batch) tracker.received(r.offset());
            var got = new ArrayList<Long>(); batch.forEach(r -> got.add(r.offset()));
            long naive = 100; while (got.contains(naive)) naive++;
            for (long o : got) tracker.finished(o);
            say("받은 것 %s, 모두 끝남%n  번호를 1씩 세면 %d에서 멈춤, 받은 목록으로 세면 %d, nextOffsets() %d", got, naive, tracker.next(), batch.nextOffsets().get(tp).offset());
        }
    }
}
