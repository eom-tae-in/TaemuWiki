package ch17;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;

/** 2,000건을 읽으며 저장하는 때만 바꿔 시간을 재요. 처리 시간은 0으로 두었어요. */
public class CommitCost {
    static final int ALL = 2000;
    public static void main(String[] args) throws Exception {
        String topic = topic("commit-cost", 1);
        try (var p = producer("linger.ms", 20)) { for (int i = 0; i < ALL; i++) p.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i)); }
        run(topic, "poll마다 commitSync");                       // 준비 운동
        for (String how : List.of("한 건마다 commitSync", "한 건마다 commitAsync", "poll마다 commitSync")) say("%s", run(topic, how));
    }
    static String run(String topic, String how) throws Exception {
        var tp = new TopicPartition(topic, 0); String group = group("cost");
        try (var c = consumer(group, "max.poll.records", 500)) {
            c.assign(List.of(tp)); c.poll(Duration.ZERO); c.seekToBeginning(List.of(tp));
            int n = 0; long t0 = System.nanoTime();
            while (n < ALL) {
                var batch = c.poll(Duration.ofSeconds(1));
                for (var r : batch) {
                    n++;
                    if (how.startsWith("한 건")) {
                        var next = Map.of(tp, new OffsetAndMetadata(r.offset() + 1));
                        if (how.endsWith("Sync")) c.commitSync(next); else c.commitAsync(next, null);
                    }
                }
                if (how.startsWith("poll")) c.commitSync();
            }
            long ms = (System.nanoTime() - t0) / 1_000_000;
            return "%s → %,dms, 꺼지면 다시 할 것 %s".formatted(how, ms, how.startsWith("poll") ? "최대 500건" : how.endsWith("Sync") ? "최대 1건" : "답을 못 받은 커밋만큼");
        }
    }
}
