package lab;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 두 클러스터를 나눠 불러요. MAIN은 본래 쓰던 곳, DR은 재해에 대비한 곳(disaster recovery)이에요. */
public final class Sites {
    private Sites() {}
    public static final String MAIN = BS, DR = local(Objects.requireNonNullElse(System.getenv("BS_DR"), ""));

    public static Admin adminAt(String site) { return Admin.create(Map.of("bootstrap.servers", site, "default.api.timeout.ms", "15000", "request.timeout.ms", "5000")); }
    public static KafkaConsumer<String, String> consumerAt(String site, String group, Object... more) {
        var all = new ArrayList<Object>(List.of("bootstrap.servers", site)); all.addAll(List.of(more)); return consumer(group, all.toArray());
    }
    public static List<ConsumerRecord<String, String>> allAt(String site, String topic) { return all(topic, "bootstrap.servers", site); }
    public static long endAt(String site, String topic) throws Exception {
        var tp = new TopicPartition(topic, 0);
        try (var a = adminAt(site)) { return a.listOffsets(Map.of(tp, OffsetSpec.latest())).all().get(15, TimeUnit.SECONDS).get(tp).offset(); }
        catch (java.util.concurrent.ExecutionException notYet) { return 0; }
    }
    public static Long savedAt(String site, String group, String topic) throws Exception {
        try (var a = adminAt(site)) { var o = a.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(15, TimeUnit.SECONDS).get(new TopicPartition(topic, 0)); return o == null ? null : o.offset(); }
    }
    /** 베끼는 일(MirrorMaker 2)만 멈추거나 다시 켜요. */
    public static void copying(boolean on) throws Exception {
        var env = java.nio.file.Files.readString(java.nio.file.Path.of(".runtime", Objects.requireNonNullElse(System.getenv("KF_NAME"), "single") + "-mirror.env")); check(env.contains(DR), "다른 클러스터예요");
        check(new ProcessBuilder(on ? "./mirror/start.sh" : "./mirror/stop.sh", "copy").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0, "MirrorMaker 2");
    }
    /** 그 클러스터의 브로커를 인사 없이 죽여요. 내가 켠 것만요. */
    public static void killMain() throws Exception { new ProcessBuilder("kill", "-KILL", System.getenv("BROKER_PID")).start().waitFor(); }
    /** 죽인 main을 같은 저장소로 다시 켜요. */
    public static void bootMain() throws Exception { check(new ProcessBuilder("./single/start.sh", "boot").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0, "main을 다시 켜지 못했어요"); }
}
