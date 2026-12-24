package ch23;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** 반납을 읽어 보상 계산 결과를 다른 토픽에 써요. 도중에 진짜로 세 번 죽였다가 다시 켜고, 결과가 몇 줄인지 세요. */
public class Transform {
    static final int ALL = 60;

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0].equals("tx"), args[1], args[2], args[3], Integer.parseInt(args[4])); return; }
        for (String how : List.of("plain", "tx")) {
            String in = topic("tf-in", 1), out = topic("tf-out", 1), group = group("tf");
            try (var p = producer("linger.ms", 5)) { for (int i = 0; i < ALL; i++) p.send(new ProducerRecord<>(in, "A:R" + i, "E" + i)); }
            for (int die : new int[] {15, 25, 15, -1}) spawn(Transform.class, how, in, out, group, "" + die).waitFor();   // 처리한 건수가 이만큼이면 죽어요
            var raw = all(out); var seen = all(out, "isolation.level", "read_committed");
            say("%s%n  입력 %d건, 출력 토픽에 적힌 줄 %d, 확정된 줄 %d, 두 번 나온 대여 %d건, 빠진 대여 %d건", how.equals("tx") ? "Kafka 트랜잭션으로 묶음" : "결과를 보내고 위치를 저장",
                    ALL, raw.size(), seen.size(), seen.size() - distinct(seen), ALL - distinct(seen));
        }
    }
    static long distinct(List<ConsumerRecord<String, String>> l) { return l.stream().map(ConsumerRecord::key).distinct().count(); }

    static void child(boolean tx, String in, String out, String group, int die) throws Exception {
        var tp = new TopicPartition(in, 0); int done = 0;
        try (var c = consumer(group, "isolation.level", "read_committed", "max.poll.records", 10); var p = tx ? producer("transactional.id", "tf-" + group + "-0") : producer()) {
            if (tx) p.initTransactions();
            c.assign(List.of(tp));
            while (c.position(tp) < ALL) {
                // #region loop
                var batch = c.poll(Duration.ofSeconds(5));
                if (tx) p.beginTransaction();
                for (var r : batch) {
                    p.send(new ProducerRecord<>(out, r.key(), "200점")).get();
                    if (++done == die) Runtime.getRuntime().halt(137);     // 묶음 한가운데서 죽어요
                }
                if (tx) {
                    p.sendOffsetsToTransaction(batch.nextOffsets(), c.groupMetadata());
                    p.commitTransaction();                                 // 결과와 읽은 위치를 함께
                } else c.commitSync();
                // #endregion
            }
        }
    }
}
