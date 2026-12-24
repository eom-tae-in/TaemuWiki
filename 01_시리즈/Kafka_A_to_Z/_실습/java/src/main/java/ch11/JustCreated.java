package ch11;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** 토픽을 만들자마자 많이 보내면, 준비가 덜 된 파티션이 앞 묶음만 거절하는 때가 있어요. 서른 번씩 해 봐요. */
public class JustCreated {
    static final int ROUNDS = 30, PARTITIONS = 12, RECORDS = 12_000;

    static void rounds(String label, boolean ask) throws Exception {
        int hit = 0, lost = 0; var kinds = new TreeSet<String>();
        try (var admin = admin()) {
            for (int n = 0; n < ROUNDS; n++) {
                String topic = "lab06-just-" + Integer.toHexString(ThreadLocalRandom.current().nextInt(0x10000, 0x100000));
                admin.createTopics(List.of(new NewTopic(topic, PARTITIONS, (short) 1))).all().get(20, TimeUnit.SECONDS);
                await(20, "안내장에 리더가 다 적힘", () -> { try { return admin.describeTopics(List.of(topic)).allTopicNames().get().get(topic).partitions().stream().allMatch(p -> p.leader() != null); } catch (ExecutionException notYet) { return false; } });
                // #region ask
                if (ask) {                                     // 파티션의 리더가 직접 답할 때까지 기다려요
                    var all = new HashMap<TopicPartition, OffsetSpec>();
                    for (int i = 0; i < PARTITIONS; i++)
                        all.put(new TopicPartition(topic, i), OffsetSpec.latest());
                    admin.listOffsets(all).all().get();
                }
                // #endregion
                var failed = new AtomicInteger();
                try (var p = producer("linger.ms", 5, "delivery.timeout.ms", 3000, "request.timeout.ms", 2000)) {
                    for (int i = 0; i < RECORDS; i++)
                        p.send(new ProducerRecord<>(topic, i % PARTITIONS, "A:R" + i, "E" + i), (m, e) -> { if (e != null) { failed.incrementAndGet(); kinds.add(e.getClass().getSimpleName()); } });
                }
                if (failed.get() > 0) { hit++; lost += failed.get(); }
                admin.deleteTopics(List.of(topic)).all().get(20, TimeUnit.SECONDS);
            }
        }
        say("%s%s%s%s", wide(label, 36), wide("%d번 가운데 %d번".formatted(ROUNDS, hit), 20), wide("%,d건".formatted(lost), 12), kinds.isEmpty() ? "" : String.join(", ", kinds));
    }

    public static void main(String[] args) throws Exception {
        say("%s%s%s%s", wide("토픽을 만든 뒤", 36), wide("실패가 난 적", 20), wide("실패한 것", 12), "예외");
        rounds("안내장에 리더가 보이면 보냄", false);
        rounds("파티션마다 끝 번호를 물어보고 보냄", true);
    }
}
