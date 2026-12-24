package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.common.*;

/** 리더가 바뀔 때마다 대(代)를 하나 올리고, 레코드 묶음마다 누구의 대에 적었는지 남겨요. */
public class Epochs {
    public static void main(String[] args) throws Exception {
        String topic = placed("epochs", List.of(1, 2, 3), "min.insync.replicas=2");
        put(topic, "E1"); put(topic, "E2");
        cluster("kill", "1"); await(30, "새 리더", () -> isr(topic).get(0) > 1 && isr(topic).size() == 2);
        put(topic, "E3");
        cluster("boot", "1"); await(60, "ISR 3", () -> isr(topic).size() == 3);
        try (var admin = admin()) { admin.electLeaders(ElectionType.PREFERRED, Set.of(new TopicPartition(topic, 0))).all().get(20, TimeUnit.SECONDS); }
        await(20, "1번이 다시 리더", () -> isr(topic).get(0) == 1);
        put(topic, "E4");
        say("%n[소비자가 받은 것]");
        // #region epoch
        for (var r : all(topic))
            say("오프셋 %d  %s  %d대 리더가 적음",
                r.offset(), r.value(), r.leaderEpoch().get());
        // #endregion
        for (int node : List.of(1, 3)) {
            Path f = Path.of(System.getenv("RUN"), "node" + node, "data", topic + "-0", "leader-epoch-checkpoint");
            say("%n[%d번 디스크의 leader-epoch-checkpoint]  대, 시작 오프셋", node);
            await(10, "파일", () -> Files.exists(f) && Files.readAllLines(f).size() >= 5);
            Files.readAllLines(f).stream().skip(2).forEach(x -> say("%s", x));
        }
    }
    static void put(String topic, String value) throws Exception {
        try (var p = producer()) { say("%s → 오프셋 %d, 리더 %d번", value, send(p, topic, 0, "A:R1", value).offset(), isr(topic).get(0)); }
    }
}
