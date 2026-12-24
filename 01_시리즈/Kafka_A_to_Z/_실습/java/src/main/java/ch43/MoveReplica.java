package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.config.ConfigResource;

/** 60MB짜리 파티션의 사본을 2번에서 3번으로 옮겨요. 속도 제한이 없을 때와 있을 때 걸린 시간, 그동안의 보내기를 재요. */
public class MoveReplica {
    public static void main(String[] args) throws Exception {
        for (long rate : new long[] {0, 5_000_000}) {
            String topic = placed("move", List.of(1, 2)); var tp = new TopicPartition(topic, 0);
            try (var p = producer("max.request.size", 2_000_000, "buffer.memory", 100_000_000)) { for (int i = 0; i < 60; i++) send(p, topic, 0, "A:R1", "x".repeat(1_000_000)); }
            say("%n[%s]", rate == 0 ? "속도 제한 없이" : "초당 5MB로 제한하고");
            try (var admin = admin(); var one = producer("linger.ms", 0)) {
                for (int i = 0; i < 30; i++) send(one, topic, 0, "A:R1", "warm");
                if (rate > 0) throttle(admin, topic, rate, AlterConfigOp.OpType.SET);
                say("  시작     %s", state(topic)); long t = System.nanoTime(); boolean told = false; var took = new ArrayList<Double>();
                // #region move
                var to = new NewPartitionReassignment(List.of(1, 3));
                admin.alterPartitionReassignments(Map.of(tp, Optional.of(to)))
                    .all().get(20, TimeUnit.SECONDS);
                // #endregion
                while (!admin.listPartitionReassignments().reassignments().get(20, TimeUnit.SECONDS).isEmpty()) {
                    if (!told) { say("  옮기는 중 %s", state(topic)); told = true; }
                    long s = System.nanoTime(); send(one, topic, 0, "A:R1", "during"); took.add((System.nanoTime() - s) / 1e6); Thread.sleep(20);
                }
                double sec = (System.nanoTime() - t) / 1e9; await(20, "옛 사본 지우기", () -> part(topic).replicas().size() == 2);
                say("  끝       %s", state(topic)); Collections.sort(took);
                say("  걸린 시간 %.1f초, 그동안 보내기의 답: 중앙값 %.0f ms, 가장 긴 것 %.0f ms", sec, took.get(took.size() / 2), took.getLast());
                if (rate > 0) throttle(admin, topic, rate, AlterConfigOp.OpType.DELETE);
            }
        }
    }
    // #region throttle
    static void throttle(Admin admin, String topic, long rate, AlterConfigOp.OpType how) throws Exception {
        var change = new HashMap<ConfigResource, Collection<AlterConfigOp>>();
        change.put(new ConfigResource(ConfigResource.Type.TOPIC, topic), List.of(
            new AlterConfigOp(new ConfigEntry("leader.replication.throttled.replicas", "0:1,0:2"), how),
            new AlterConfigOp(new ConfigEntry("follower.replication.throttled.replicas", "0:3"), how)));
        for (String broker : List.of("1", "2", "3"))
            change.put(new ConfigResource(ConfigResource.Type.BROKER, broker), List.of(
                new AlterConfigOp(new ConfigEntry("leader.replication.throttled.rate", "" + rate), how),
                new AlterConfigOp(new ConfigEntry("follower.replication.throttled.rate", "" + rate), how)));
        admin.incrementalAlterConfigs(change).all().get(20, TimeUnit.SECONDS);
    }
    // #endregion
    static String state(String topic) throws Exception { var p = part(topic); return "사본 " + p.replicas().stream().map(n -> n.id()).toList() + "  ISR " + ids(p.isr()); }
}
