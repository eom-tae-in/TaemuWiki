package ch23;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import lab.Ledger;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** D06: Kafka 트랜잭션 안에서 DB에 지급하고, Kafka 트랜잭션만 취소해요. DB는 되돌아가지 않아요. */
public class DbInside {
    public static void main(String[] args) throws Exception { run(false); run(true); }

    static void run(boolean guard) throws Exception {
        String in = topic("db-in", 1), out = topic("db-out", 1), group = group("db"); var tp = new TopicPartition(in, 0);
        say("%s", guard ? "대여 번호가 기본키인 원장" : "막는 키가 없는 원장");
        try (var p = producer()) { send(p, in, 0, "A:R1", "E1,200"); }
        try (var ledger = new Ledger(guard); var tx = producer("transactional.id", out); var c = consumer(group, "isolation.level", "read_committed")) {
            tx.initTransactions(); c.assign(List.of(tp));
            for (String end : List.of("취소", "확정")) {
                c.seek(tp, 0);
                // #region both
                var batch = c.poll(Duration.ofSeconds(5));
                var r = batch.iterator().next();
                tx.beginTransaction();
                tx.send(new ProducerRecord<>(out, r.key(), "지급 완료"));
                boolean fresh = ledger.pay(r.key(), end + "된 시도");       // DB 커밋은 여기서 이미 끝나요
                tx.sendOffsetsToTransaction(batch.nextOffsets(), c.groupMetadata());
                if (end.equals("취소")) tx.abortTransaction();
                else tx.commitTransaction();
                // #endregion
                say("  Kafka 트랜잭션 %s → 이번 지급 %s, 원장 %d줄, 잔액 %,d점, 저장한 위치 %s", end, fresh ? "됨" : "막힘", ledger.rows().size(), ledger.balance(), Objects.requireNonNullElse(saved(group, in, 0), "없음"));
            }
        }
        say("  확정된 결과 %d건", all(out, "isolation.level", "read_committed").size());
    }
}
