package ch06;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;

/** 그룹이 오래 비어 있으면 저장한 위치가 사라져요. 이 브로커는 1분으로 줄여 뒀어요(기본 7일). */
public class GroupExpired {
    public static void main(String[] args) throws Exception {
        String topic = topic("expired", 1), group = group("batch");
        try (var p = producer()) {
            for (int i = 0; i < 3; i++) send(p, topic, 0, "A:R" + i, "반납 " + i);
            try (var c = consumer(group)) { c.subscribe(List.of(topic)); take(c, 3); c.commitSync(); }
            say("그룹을 끄기 직전 → 저장한 위치 %d", saved(group, topic, 0));
            for (int i = 3; i < 5; i++) send(p, topic, 0, "A:R" + i, "반납 " + i);      // 꺼진 동안 두 건이 더 왔어요
        }
        long since = System.nanoTime();
        await(110, "위치 만료", () -> saved(group, topic, 0) == null);
        long seconds = Duration.ofNanos(System.nanoTime() - since).toSeconds();
        check(seconds >= 55, "너무 일찍 사라졌어요: " + seconds);
        say("1분쯤 뒤 → 저장한 위치 %s", saved(group, topic, 0));
        for (String reset : List.of("latest", "earliest")) {
            try (var c = consumer(group(reset), "auto.offset.reset", reset)) {
                c.subscribe(List.of(topic));
                say("%s로 다시 켜면 → 읽은 번호 %s", reset, during(c, 4000).stream().map(r -> r.offset()).toList());
            }
        }
    }
}
