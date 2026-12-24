package ch46;

import static lab.Lab.*;
import static lab.Secure.rule;
import static org.apache.kafka.common.acl.AclOperation.READ;
import static org.apache.kafka.common.resource.PatternType.LITERAL;
import static org.apache.kafka.common.resource.ResourceType.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.admin.Admin;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.*;
import org.springframework.kafka.event.ConsumerStoppedEvent;

/** 읽을 권한이 없는 리스너는 조용히 멈추거나, 켜진 채로 파티션 없이 놀아요. 앱은 멀쩡히 켜져 있어요. 나중에 권한을 줬을 때 언제 돌아오는지도 봐요.
 *  first를 붙이면 그룹을 한 번도 안 쓴 새 클러스터에서 한 줄만 돌려요. */
public class StoppedQuietly {
    static final List<String> got = new CopyOnWriteArrayList<>(), stopped = new CopyOnWriteArrayList<>();

    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "rewards", groupId = "${group}", topics = "${topic}") void on(String value) { got.add(value); }
        @EventListener void on(ConsumerStoppedEvent e) { stopped.add(e.getReason().name()); }
    }

    /** missing: 처음에 빠진 권한, more: 더할 설정 */
    static void row(Admin boss, String missing, String retry, String... more) throws Exception {
        String user = "app-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000)), pw = Secure.password(), topic = Secure.topic(boss, "quiet", 1); got.clear(); stopped.clear(); Secure.user(boss, user, pw);
        if (!missing.contains("그룹")) Secure.allow(boss, rule(user, GROUP, user, LITERAL, READ));
        if (!missing.contains("토픽")) Secure.allow(boss, rule(user, TOPIC, topic, LITERAL, READ));
        // #region props
        var props = Map.<String, Object>of(
                "spring.kafka.security.protocol", "SASL_SSL",
                "spring.kafka.ssl.trust-store-type", "PEM",
                "spring.kafka.ssl.trust-store-location",
                        "file:" + Secure.KEYS + "/ca.pem",
                "spring.kafka.properties.sasl.mechanism", "SCRAM-SHA-512",
                "spring.kafka.properties.sasl.jaas.config", """
                    org.apache.kafka.common.security.scram.ScramLoginModule
                    required username="%s" password="%s";""".formatted(user, pw));
        // #endregion
        var args = new ArrayList<>(List.of("--topic=" + topic, "--group=" + user)); args.addAll(List.of(more));
        try (var ctx = new SpringApplicationBuilder(App.class).properties(props).properties("logging.level.root=off", "spring.kafka.consumer.auto-offset-reset=earliest").run(args.toArray(String[]::new))) {
            var box = ctx.getBean(KafkaListenerEndpointRegistry.class).getListenerContainer("rewards"); Thread.sleep(6000);
            check(ctx.isRunning(), "앱은 켜져 있어요"); boolean on = box.isRunning() && stopped.isEmpty(); int hold = on && box.getAssignedPartitions() != null ? box.getAssignedPartitions().size() : 0;
            Secure.allow(boss, rule(user, TOPIC, topic, LITERAL, READ), rule(user, GROUP, user, LITERAL, READ));
            try (var p = bossProducer()) { p.send(new org.apache.kafka.clients.producer.ProducerRecord<>(topic, "A:R1", "E1")).get(); }
            long t = System.nanoTime(); while (got.isEmpty() && System.nanoTime() - t < 30_000_000_000L) Thread.sleep(100);
            say("%s%s%s%s", wide(missing, 14), wide(retry, 22), wide(on ? "켜짐, 파티션 " + hold + "개" : "꺼짐 " + stopped, 20), got.isEmpty() ? "30초가 지나도 못 받음" : "%.0f초 안에 받음".formatted(Math.ceil((System.nanoTime() - t) / 1e9)));
        }
    }

    public static void main(String[] args) throws Exception {
        String again = "--spring.kafka.listener.auth-exception-retry-interval=2s";
        try (var boss = Secure.boss()) {
            say("%s%s%s%s", wide("없는 권한", 14), wide("다시 해 보는 간격", 22), wide("6초 뒤의 리스너", 20), "권한을 준 뒤");
            if (args.length > 0) { row(boss, "토픽과 그룹", "2초", again); return; }
            boss.listConsumerGroupOffsets("already-used").partitionsToOffsetAndMetadata().get(30, TimeUnit.SECONDS);   // 그룹을 이미 쓰고 있는 보통의 클러스터로 만들어요
            row(boss, "토픽과 그룹", "안 정함(기본)");
            row(boss, "그룹만", "2초", again);
            row(boss, "토픽과 그룹", "2초", again);
            row(boss, "토픽만", "2초", again);
            row(boss, "토픽만", "2초, 안내장도 5초", again, "--spring.kafka.properties.metadata.max.age.ms=5000");
        }
    }
    static org.apache.kafka.clients.producer.KafkaProducer<String, String> bossProducer() throws Exception {
        var p = new Properties(); try (var in = java.nio.file.Files.newInputStream(java.nio.file.Path.of(System.getenv("RUN"), "admin.properties"))) { p.load(in); }
        var flat = new ArrayList<Object>(); p.forEach((k, v) -> { flat.add(k); flat.add(v); }); return producer(flat.toArray());
    }
}
