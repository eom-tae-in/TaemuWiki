package ch40;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.regex.Pattern;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;

/** 여러 일을 시킨 다음, 1번 컨트롤러의 디스크에 있는 메타데이터 로그를 풀어서 무엇이 적혔는지 봐요. */
public class WhatIsWritten {
    interface Work { void run() throws Exception; }

    public static void main(String[] args) throws Exception {
        String topic = "lab06-meta-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        step("토픽 만들기 (파티션 1, 복제본 3)", () -> {
            try (var admin = admin()) { admin.createTopics(List.of(new NewTopic(topic, Map.of(0, List.of(3, 1, 2))))).all().get(); }
            await(20, "ISR 3", () -> isr(topic).size() == 3); });
        step("설정 바꾸기 (min.insync.replicas=2)", () -> {
            var at = new ConfigResource(ConfigResource.Type.TOPIC, topic);
            var two = new AlterConfigOp(new ConfigEntry("min.insync.replicas", "2"), AlterConfigOp.OpType.SET);
            try (var admin = admin()) { admin.incrementalAlterConfigs(Map.of(at, List.of(two))).all().get(); } });
        step("레코드 세 건 보내기", () -> { try (var p = producer("enable.idempotence", "false")) { for (int i = 1; i <= 3; i++) send(p, topic, 0, "A:R1", "E" + i); } });
        step("소비자 그룹으로 읽고 커밋하기", () -> { try (var c = consumer(group("meta"))) { c.subscribe(List.of(topic)); take(c, 3); c.commitSync(); } });
        step("리더인 3번 죽이기", () -> { cluster("kill", "3"); await(30, "새 리더", () -> isr(topic).get(0) > 0 && !isr(topic).contains(3)); });
        step("3번 다시 켜기", () -> { cluster("boot", "3"); await(60, "ISR 3", () -> isr(topic).size() == 3); });
        try (var admin = admin()) { say("%n지금 상태: 리더 %d번, ISR %s", part(topic).leader().id(), ids(part(topic).isr())); }
    }

    static long seen = -1;
    static void step(String what, Work work) throws Exception {
        if (seen < 0) seen = quorum().highWatermark();
        work.run(); Thread.sleep(600);
        say("%n[%s]", what);
        // #region dump
        String at = System.getenv("RUN") + "/node1/data/__cluster_metadata-0/";
        var lines = tool("kafka-dump-log.sh", "--cluster-metadata-decoder",
            "--files", at + "00000000000000000000.log");
        // #endregion
        long from = seen; int shown = 0; var internal = new TreeMap<String, Integer>();
        for (String line : lines) {
            var m = Pattern.compile("^\\| offset: (\\d+) .*payload: \\{\"type\":\"(\\w+)\",\"version\":\\d+,\"data\":(.*)}$").matcher(line);
            if (!m.find() || Long.parseLong(m.group(1)) < from || m.group(2).matches("NO_OP_RECORD|\\w+_TRANSACTION_RECORD|CLEAR_ELR_RECORD")) continue;
            seen = Long.parseLong(m.group(1)) + 1;
            String id = one(m.group(3), "topicId"), name = names.getOrDefault(id, one(m.group(3), "resourceName"));
            if (m.group(2).equals("TOPIC_RECORD")) names.put(id, name = one(m.group(3), "name"));
            if (name.startsWith("__")) { internal.merge(name, 1, Integer::sum); continue; }
            shown++;
            say("  %-34s %s", m.group(2), brief(m.group(2), m.group(3)));
        }
        internal.forEach((n, c) -> say("  (내부 토픽 %s에 대한 것 %d줄)", n, c));
        if (shown == 0 && internal.isEmpty()) say("  적힌 것 없음");
    }

    static final Map<String, String> names = new HashMap<>();
    static String one(String json, String field) { var m = Pattern.compile("\"" + field + "\":(\"[^\"]*\"|\\[[^]]*]|-?\\w+)").matcher(json); return m.find() ? m.group(1).replace("\"", "") : ""; }
    static String brief(String type, String json) {
        var keep = switch (type) {
            case "TOPIC_RECORD" -> List.of("name");
            case "PARTITION_RECORD" -> List.of("replicas", "isr", "leader", "leaderEpoch");
            case "PARTITION_CHANGE_RECORD" -> List.of("isr", "leader", "eligibleLeaderReplicas");
            case "CONFIG_RECORD" -> List.of("name", "value");
            case "BROKER_REGISTRATION_CHANGE_RECORD" -> List.of("brokerId", "fenced", "inControlledShutdown");
            case "REGISTER_BROKER_RECORD" -> List.of("brokerId", "brokerEpoch");
            case "REGISTER_CONTROLLER_RECORD" -> List.of("controllerId");
            case "PRODUCER_IDS_RECORD" -> List.of("brokerId", "nextProducerId");
            default -> List.<String>of(); };
        var out = new StringJoiner(" ");
        for (String f : keep) { String v = one(json, f); if (!v.isEmpty() && !v.equals("null")) out.add(f + "=" + v); }
        return out.toString();
    }
}
