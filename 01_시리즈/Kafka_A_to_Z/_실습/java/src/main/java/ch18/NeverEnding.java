package ch18;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.*;

/** 한 묶음을 처리하는 시간이 poll 제한보다 길면 같은 묶음을 끝없이 다시 해요. 제한은 2초로 줄였어요. */
public class NeverEnding {
    public static void main(String[] args) throws Exception { run(5); run(2); }

    static void run(int batch) throws Exception {
        String topic = topic("never", 1), group = group("never");
        try (var p = producer()) { for (int i = 0; i < 10; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
        var diary = new ArrayList<String>();
        // #region settings
        Object[] settings = {"max.poll.records", batch, "max.poll.interval.ms", 2000};
        // #endregion
        say("한 번에 %d건씩, 한 건에 0.6초 → 한 묶음에 %.1f초", batch, batch * 0.6);
        int work = 0;
        try (var c = consumer(group, settings)) {
            c.subscribe(List.of(topic));
            long until = System.nanoTime() + 9_000_000_000L;
            while (System.nanoTime() < until && !Long.valueOf(10).equals(saved(group, topic, 0))) {
                var records = c.poll(Duration.ofMillis(500));
                if (records.isEmpty()) continue;
                long first = records.iterator().next().offset();
                for (var r : records) { Thread.sleep(600); work++; }
                try { c.commitSync(); diary.add(first + "번부터 " + records.count() + "건 저장됨"); }
                catch (CommitFailedException e) { diary.add(first + "번부터 " + records.count() + "건 거절됨"); }
            }
        }
        for (int i = 0; i < diary.size(); i += 3) say("  %s", String.join(", ", diary.subList(i, Math.min(diary.size(), i + 3))));
        say("  처리한 횟수 %d, 저장한 위치 %s", work, Objects.requireNonNullElse(saved(group, topic, 0), "없음"));
    }
}
