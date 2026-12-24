package ch46;

import static lab.Lab.*;

import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;

/** G05: 반납, 보상, 통계 서비스에 일에 필요한 권한만 주고, 되어야 하는 것과 안 되어야 하는 것을 모두 해 봐요. */
public class LeastPrivilege {
    interface Try { void go() throws Exception; }
    static final Map<String, String> pw = new HashMap<>();
    static int wrong = 0;

    static void row(String app, String did, boolean expect, Try what) {
        String got; try { what.go(); got = "됨"; } catch (Exception e) { got = Trio.why(e); }
        boolean asExpected = expect == got.equals("됨"); if (!asExpected) wrong++;
        say("%s%s%s%s", wide(app, 7), wide(did, 34), got, asExpected ? "" : "   ← 기대와 달라요");
    }
    static Object[] as(String app, Object... more) { return Secure.as(app, pw.get(app), more); }
    static void write(String app, String topic) throws Exception { try (var p = producer(as(app, "max.block.ms", 5000))) { send(p, topic, 0, "A:R1", "E1,200"); } }
    static void read(String app, String topic, String group) throws Exception {
        try (var c = consumer(group, as(app))) { c.subscribe(List.of(topic)); for (long end = System.nanoTime() + 10_000_000_000L; System.nanoTime() < end; ) if (!c.poll(Duration.ofMillis(200)).isEmpty()) { c.commitSync(); return; } throw new TimeoutException(); }
    }
    static void inTx(String app, String topic, String id) throws Exception { try (var p = producer(as(app, "transactional.id", id, "max.block.ms", 5000))) { p.initTransactions(); p.beginTransaction(); send(p, topic, 0, "A:R2", "E2,200"); p.commitTransaction(); } }

    public static void main(String[] args) throws Exception {
        try (var boss = Secure.boss()) {
            String returns = Secure.topic(boss, "returns", 1), dlt = Secure.topic(boss, "returns-dlt", 1);
            for (String app : List.of("returns", "rewards", "stats")) { pw.put(app, Secure.password()); Secure.user(boss, app, pw.get(app)); }
            check(new ProcessBuilder("./secure/grant.sh", returns, dlt).inheritIO().start().waitFor() == 0, "권한 주기"); Thread.sleep(500);
            say("%s%s%s", wide("앱", 7), wide("해 본 것", 34), "결과");
            row("반납", "반납 토픽에 쓰기", true, () -> write("returns", returns));
            row("반납", "트랜잭션 returns-1로 쓰기", true, () -> inTx("returns", returns, "returns-1"));
            row("반납", "반납 토픽 읽기(그룹 rewards)", false, () -> read("returns", returns, "rewards"));
            row("반납", "트랜잭션 rewards-1로 쓰기", false, () -> inTx("returns", returns, "rewards-1"));
            row("보상", "반납 읽기(그룹 rewards)", true, () -> read("rewards", returns, "rewards"));
            row("보상", "격리 토픽에 쓰기", true, () -> write("rewards", dlt));
            row("보상", "가짜 반납을 만들어 쓰기", false, () -> write("rewards", returns));
            row("보상", "격리 토픽 읽기", false, () -> read("rewards", dlt, "rewards"));
            row("통계", "반납 읽기(그룹 stats)", true, () -> read("stats", returns, "stats"));
            row("통계", "그룹 rewards로 끼어들기", false, () -> read("stats", returns, "rewards"));
            row("통계", "그룹 rewards의 위치 옮기기", false, () -> { try (var a = Admin.create(config(as("stats")))) { a.alterConsumerGroupOffsets("rewards", Map.of(new TopicPartition(returns, 0), new OffsetAndMetadata(99))).all().get(10, TimeUnit.SECONDS); } });
            row("통계", "토픽 만들기", false, () -> { try (var a = Admin.create(config(as("stats")))) { a.createTopics(List.of(new NewTopic("lab06-mine", 1, (short) 1))).all().get(10, TimeUnit.SECONDS); } });
            row("통계", "반납 토픽 지우기", false, () -> { try (var a = Admin.create(config(as("stats")))) { a.deleteTopics(List.of(returns)).all().get(10, TimeUnit.SECONDS); } });
            try (var a = Admin.create(config(as("stats")))) { say("%n통계 서비스에게 보이는 토픽 → %d개 가운데 %d개", boss.listTopics().names().get(10, TimeUnit.SECONDS).size(), a.listTopics().names().get(10, TimeUnit.SECONDS).size()); }
            say("기대와 다른 것 %d건", wrong);
            var log = Files.readAllLines(Path.of(System.getenv("RUN"), "log", "kafka-authorizer.log")).stream().filter(l -> l.contains("Denied") && l.contains("User:stats") && l.contains("rewards")).findFirst().orElse("없음");
            say("%n브로커가 남긴 거절 기록 한 줄%n%s", log.replaceAll("^\\[[^]]*] ", "").replaceAll("(.{76}\\S*) ", "$1\n  "));
        }
    }
}
