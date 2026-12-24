package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.common.*;

/** 덜 따라온 복제본을 억지로 리더로 뽑으면 무엇을 잃을까요? 소비자가 저장한 위치에 리더의 대를 함께 적었을 때와 안 적었을 때를 견줘요(ROLES=split). */
public class Unclean {
    public static void main(String[] args) throws Exception {
        String topic = placed("unclean", List.of(1, 2, 3), "min.insync.replicas=1");
        String withEpoch = group("with-epoch"), noEpoch = group("no-epoch"); var paid = new TreeMap<String, List<String>>();
        put(topic, "E1");
        cluster("stop", "2", "3"); await(30, "ISR 1", () -> isr(topic).size() == 1);
        say("2번과 3번이 꺼진 동안 E2 → 성공, 오프셋 %d (사본은 1번에만)", put(topic, "E2"));
        for (String g : List.of(withEpoch, noEpoch)) paid.put(g, new ArrayList<>(read(topic, g, 2, g.equals(withEpoch))));
        say("보상 그룹이 읽고 지급한 것: %s", paid.get(noEpoch));
        cluster("stop", "1"); cluster("boot", "2", "3"); Thread.sleep(4000);
        say("%n1번이 꺼지고 2번, 3번이 돌아옴: 리더 %s, ELR %s", part(topic).leader() == null || part(topic).leader().isEmpty() ? "없음" : "있음", ids(part(topic).elr()));
        // #region unclean
        try (var admin = admin()) {
            var p0 = new TopicPartition(topic, 0);
            admin.electLeaders(ElectionType.UNCLEAN, Set.of(p0))
                .all().get(20, TimeUnit.SECONDS);
        }
        // #endregion
        await(20, "리더", () -> isr(topic).get(0) > 0);
        say("억지로 뽑은 뒤: 리더 %d번, 남은 것 %s", isr(topic).get(0), all(topic).stream().map(r -> r.value()).toList());
        say("그 뒤에 보낸 E3 → 성공, 오프셋 %d%n", put(topic, "E3"));
        say("그룹의 위치를 둔 __consumer_offsets: %s", leaderless("__consumer_offsets"));
        say("%n1번 디스크, 돌아오기 전: %s", disk(1, topic));
        cluster("boot", "1"); await(60, "ISR 3", () -> isr(topic).size() == 3);
        say("1번 디스크, 돌아온 뒤:   %s%n", disk(1, topic));
        for (String g : List.of(withEpoch, noEpoch)) {
            paid.get(g).addAll(read(topic, g, 1, true));
            say("%s 지급한 것 %-12s 저장한 위치 %d, 끝 %d, 밀린 양 %d", g.equals(withEpoch) ? "리더의 대까지 저장한 그룹" : "번호만 저장한 그룹       ",
                paid.get(g), saved(g, topic, 0), end(topic, 0), end(topic, 0) - saved(g, topic, 0));
        }
    }
    static String leaderless(String topic) throws Exception {
        try (var admin = admin()) {
            var parts = admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions();
            return "파티션 " + parts.size() + "개 가운데 " + parts.stream().filter(p -> p.leader() == null || p.leader().isEmpty()).count() + "개가 리더 없음";
        }
    }
    static long put(String t, String v) throws Exception { try (var p = producer()) { return send(p, t, 0, "A:R1", v).offset(); } }
    /** 짧게 읽고 커밋해요. epoch가 거짓이면 번호만 저장해요. 한동안 안 오면 그만둬요. */
    static List<String> read(String topic, String group, int want, boolean epoch) {
        var got = new ArrayList<String>();
        try (var c = consumer(group)) {
            c.subscribe(List.of(topic)); long until = System.nanoTime() + 9_000_000_000L;
            while (got.size() < want && System.nanoTime() < until) for (var r : c.poll(java.time.Duration.ofMillis(200))) got.add(r.value());
            if (got.isEmpty()) return got;
            var p0 = new TopicPartition(topic, 0);
            // #region commit
            if (epoch) c.commitSync();              // 읽은 자리와 리더의 대를 함께
            else c.commitSync(                      // 읽은 자리의 번호만
                Map.of(p0, new OffsetAndMetadata(c.position(p0))));
            // #endregion
        }
        return got;
    }
}
