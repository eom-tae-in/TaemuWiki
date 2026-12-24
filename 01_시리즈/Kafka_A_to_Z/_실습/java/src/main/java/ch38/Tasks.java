package ch38;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.stream.Collectors;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 일감(task)의 수는 스레드가 아니라 파티션의 수가 정해요. */
public class Tasks {
    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 4);
        for (int threads : new int[] {1, 3, 10}) {
            var b = new StreamsBuilder();
            // #region two
            b.<String, String>stream(topic)
             .groupBy((ride, event) -> ride.split(":")[0]) // 여기서 토폴로지가 둘로 나뉘어요
             .count(Materialized.as("regions"));
            // #endregion
            try (var s = run(b.build(), group("tasks"), "num.stream.threads", threads)) {
                await(20, "나눠 맡기", () -> s.metadataForLocalThreads().stream().mapToInt(m -> m.activeTasks().size()).sum() == 8);
                var per = s.metadataForLocalThreads().stream().map(m -> m.activeTasks().stream().map(t -> t.taskId().toString()).sorted().collect(Collectors.joining(" "))).sorted(java.util.Comparator.reverseOrder()).toList();
                say("스레드 %d개: 일하는 스레드 %d개, 노는 스레드 %d개", threads, per.stream().filter(x -> !x.isEmpty()).count(), per.stream().filter(String::isEmpty).count());
                if (threads < 10) per.forEach(x -> say("  %s", x));
            }
        }
    }
}
