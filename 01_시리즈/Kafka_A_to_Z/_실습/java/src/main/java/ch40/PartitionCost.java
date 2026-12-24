package ch40;

import static lab.Lab.*;
import static lab.Trio.*;

import java.io.File;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.NewTopic;

/** 파티션 10개와 1,000개. 메타데이터 로그의 줄, 디스크의 파일, 한 대를 껐을 때 옮길 리더의 수를 견줘요. */
public class PartitionCost {
    public static void main(String[] args) throws Exception {
        say("파티션  메타데이터 줄  1번 디스크의 파일  만들기  1번을 끌 때 옮긴 리더  끄는 데");
        for (int n : new int[] {10, 1000}) try (var admin = admin()) {
            String topic = "lab06-parts-" + n + "-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
            long before = quorum().highWatermark(), t = System.nanoTime();
            admin.createTopics(List.of(new NewTopic(topic, n, (short) 3))).all().get(60, TimeUnit.SECONDS);
            await(60, "모두 준비", () -> { try { var d = admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic); return d.partitions().size() == n && files(topic) >= 5 * n; } catch (Exception e) { return false; } });
            double made = (System.nanoTime() - t) / 1e9; long rows = quorum().highWatermark() - before - Math.round(made * 2);    // 0.5초마다 적는 빈 줄은 빼요
            int files = files(topic), led = led(admin, topic);
            t = System.nanoTime(); cluster("stop", "1"); double stop = (System.nanoTime() - t) / 1e9;
            await(60, "리더 옮기기", () -> led(admin, topic) == 0); cluster("boot", "1");
            await(90, "ISR 3", () -> admin.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions().stream().allMatch(p -> p.isr().size() == 3));
            say("%,5d   약 %,5d       %,6d             %3.1f초   %4d                   %.1f초", n, rows / 10 * 10, files, made, led, stop);
        }
    }
    static int files(String topic) { int n = 0; for (File d : Objects.requireNonNull(new File(System.getenv("RUN") + "/node1/data").listFiles((x, name) -> name.startsWith(topic)))) n += Objects.requireNonNull(d.list()).length; return n; }
    static int led(org.apache.kafka.clients.admin.Admin a, String topic) throws Exception { return (int) a.describeTopics(List.of(topic)).allTopicNames().get(20, TimeUnit.SECONDS).get(topic).partitions().stream().filter(p -> p.leader() != null && p.leader().id() == 1).count(); }
}
