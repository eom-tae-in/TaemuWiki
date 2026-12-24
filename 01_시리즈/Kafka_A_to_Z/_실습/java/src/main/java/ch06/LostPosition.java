package ch06;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.admin.RecordsToDelete;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 그룹은 2번까지 읽을 차례인데, 5번 앞이 모두 지워졌어요. 다시 켜면 어디서 시작할까요? */
public class LostPosition {
    public static void main(String[] args) throws Exception {
        String topic = topic("lost", 1);
        var tp = new TopicPartition(topic, 0);
        try (var p = producer(); var admin = admin()) {
            for (int i = 0; i < 8; i++) send(p, topic, 0, "A:R" + i, "반납 " + i);
            admin.deleteRecords(Map.of(tp, RecordsToDelete.beforeOffset(5))).all().get();
        }
        say("남은 번호 %d에서 %d까지, 그룹이 저장한 위치 2", start(topic, 0), end(topic, 0) - 1);
        for (String reset : List.of("earliest", "latest", "none")) {
            String group = group("late");
            try (var c = consumer(group)) { c.assign(List.of(tp)); c.commitSync(Map.of(tp, new OffsetAndMetadata(2))); }
            try (var c = consumer(group, "auto.offset.reset", reset)) {
                c.assign(List.of(tp));
                var got = new ArrayList<Long>();
                for (int i = 0; i < 10; i++) for (var r : c.poll(Duration.ofMillis(100))) got.add(r.offset());
                say("%-9s 읽은 번호 %s, 말없이 건너뛴 반납 %d건", reset, got, (got.isEmpty() ? c.position(tp) : got.get(0)) - 2);
            } catch (OffsetOutOfRangeException e) {
                say("%-9s %s. 위치 %d번이 없다며 멈춤", reset, e.getClass().getSimpleName(), e.offsetOutOfRangePartitions().get(tp));
            }
        }
        // #region guard
        long saved = 2, first = start(topic, 0);
        if (saved < first)
            say("시작하지 않아요. %d번에서 %d번까지 %d건이 지워졌어요",
                    saved, first - 1, first - saved);
        // #endregion
    }
}
