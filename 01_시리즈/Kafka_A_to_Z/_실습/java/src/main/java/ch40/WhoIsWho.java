package ch40;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.ConfigResource;

/** 브로커 세 대가 준비되면 메타데이터 투표자와 토픽 데이터의 복제본을 따로 물어요. 그리고 첫 줄을 써 봐요. */
public class WhoIsWho {
    public static void main(String[] args) throws Exception {
        String tag = Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        String ha = "lab06-ha-" + tag, strict = "lab06-strict-" + tag, rides = "lab06-rides-" + tag;
        try (var admin = admin()) {
            // #region make
            admin.createTopics(List.of(
                new NewTopic(ha, Map.of(0, List.of(1, 2, 3)))
                    .configs(Map.of("min.insync.replicas", "2")),
                new NewTopic(strict, Map.of(0, List.of(1, 2, 3)))
                    .configs(Map.of("min.insync.replicas", "3")),
                new NewTopic(rides, 3, (short) 3)))
                .all().get(20, TimeUnit.SECONDS);
            // #endregion
            for (String t : List.of(ha, strict, rides)) await(20, "ISR 3", () -> isr(t).size() == 3);

            say("[메타데이터 로그] 투표하는 컨트롤러가 관리해요");
            // #region quorum
            var q = admin.describeMetadataQuorum().quorumInfo().get(20, TimeUnit.SECONDS);
            say("활성 컨트롤러  %d번 (선거 %d번째)", q.leaderId(), q.leaderEpoch());
            say("투표자         %s", q.voters().stream().map(v -> v.replicaId()).toList());
            // #endregion
            say("따라가기만     %s", q.observers().stream().map(v -> v.replicaId()).toList());
            say("%n[토픽 데이터 로그] 파티션마다 리더와 ISR이 따로 있어요");
            say("%s리더  복제본     ISR        최소 ISR", wide("파티션", 12));
            var all = admin.describeTopics(List.of(ha, strict, rides)).allTopicNames().get(20, TimeUnit.SECONDS);
            for (String t : List.of(ha, strict, rides)) for (var p : all.get(t).partitions()) {
                var at = new ConfigResource(ConfigResource.Type.TOPIC, t);
                String min = admin.describeConfigs(List.of(at)).all().get(20, TimeUnit.SECONDS).get(at).get("min.insync.replicas").value();
                say("%s%d번   %-10s %-10s %s", wide(t.split("-")[1] + "-" + p.partition(), 12), p.leader().id(), p.replicas().stream().map(n -> n.id()).toList(), ids(p.isr()), min);
            }
            say("%n[처음 쓰기] acks=all");
            try (var producer = producer("acks", "all")) {
                for (String t : List.of(ha, strict)) say("%s성공, 오프셋 %d", wide(t.split("-")[1], 12), send(producer, t, 0, "A:R1", "E1,200").offset());
            }
        }
    }
}
