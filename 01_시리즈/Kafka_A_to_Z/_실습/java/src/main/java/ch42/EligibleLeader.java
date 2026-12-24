package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import org.apache.kafka.clients.admin.*;

/** 세 대가 차례로 꺼진 뒤, 다 가진 2번만 돌아왔을 때 리더가 될 수 있는지 봐요. ELR을 켠 때와 끈 때를 견줘요(ROLES=split). */
public class EligibleLeader {
    public static void main(String[] args) throws Exception {
        for (short level : new short[] {1, 0}) {
            // #region feature
            try (var admin = admin()) {
                var to = new FeatureUpdate(level, level == 0 ? FeatureUpdate.UpgradeType.SAFE_DOWNGRADE : FeatureUpdate.UpgradeType.UPGRADE);
                admin.updateFeatures(Map.of("eligible.leader.replicas.version", to), new UpdateFeaturesOptions()).all().get();
            }
            // #endregion
            say("%n[ELR %s]", level == 1 ? "켬(4.1부터 새 클러스터의 기본)" : "끔");
            String topic = placed("elr", List.of(1, 2, 3), "min.insync.replicas=2");
            put(topic, "E1"); look("모두 켜짐", topic);
            cluster("stop", "3"); await(30, "ISR 2", () -> isr(topic).size() == 2); put(topic, "E2"); look("3번 꺼짐", topic);
            cluster("stop", "2"); await(30, "ISR 1", () -> isr(topic).size() == 1); look("2번도 꺼짐", topic);
            try (var w = new Watch(topic, 1)) { say("  E3 보내기: %s", tryPut(topic, "E3")); }
            cluster("stop", "1"); cluster("boot", "2"); Thread.sleep(4000); look("1번도 꺼지고, 2번만 돌아옴", topic);
            say("  2번 디스크 %s, E4 보내기: %s", disk(2, topic), tryPut(topic, "E4"));
            cluster("boot", "1", "3"); await(60, "ISR 3", () -> isr(topic).size() == 3); look("모두 돌아옴", topic);
        }
    }
    static void put(String t, String v) throws Exception { try (var p = producer()) { send(p, t, 0, "A:R1", v); } }
    static String tryPut(String t, String v) { try (var p = producer("retries", 0, "enable.idempotence", "false")) { send(p, t, 0, "A:R1", v); return "성공"; } catch (Exception e) { return why(e); } }
    static void look(String when, String topic) throws Exception {
        var p = part(topic);
        say("%s리더 %s  ISR %-10s ELR %s", wide(when, 28), p.leader() == null || p.leader().isEmpty() ? "없음" : p.leader().id() + "번 ", ids(p.isr()), ids(p.elr()));
    }
}
