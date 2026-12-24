package ch05;

import static lab.Lab.*;

import java.util.stream.Collectors;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 0번부터 12번까지 적고, 취소한 트랜잭션을 하나 끼운 뒤, 한 건을 더 적어요. */
public class Gaps {
    public static void main(String[] args) throws Exception {
        String topic = topic("gaps", 1);
        try (var p = producer(); var tx = producer("transactional.id", topic)) {
            tx.initTransactions();
            // #region write
            for (int i = 0; i <= 12; i++) send(p, topic, 0, "A:R" + i, "반납 " + i);
            tx.beginTransaction();
            tx.send(new ProducerRecord<>(topic, 0, "A:R99", "취소할 반납")).get();
            tx.abortTransaction();
            await(10, "취소 표시", () -> end(topic, 0) == 15);     // 표시는 조금 뒤에 적혀요 // 기록
            send(p, topic, 0, "A:R13", "반납 13");
            // #endregion
        }
        for (String level : new String[] {"read_committed", "read_uncommitted"}) {
            var seen = all(topic, "isolation.level", level).stream().filter(r -> r.offset() >= 11)
                    .map(r -> r.offset() + "번(" + r.value() + ")").collect(Collectors.joining(", "));
            say("%-16s  %s", level, seen);
        }
        say("끝 번호  %d", end(topic, 0));
    }
}
