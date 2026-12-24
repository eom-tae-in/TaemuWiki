package ch45;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 1을 보내면 네트워크에는 몇이 흐를까요? 복제본 셋, 읽는 그룹 셋일 때 브로커의 계기판으로 재요. */
public class FanOut {
    static double sum(String name) throws Exception {
        double all = 0;
        for (int n : List.of(1, 2, 3)) try (var jmx = Jmx.node(n)) { all += jmx.orZero("kafka.server:type=BrokerTopicMetrics,name=" + name, "Count"); }
        return all / 1e6;
    }

    public static void main(String[] args) throws Exception {
        String topic = placed("fan", List.of(1, 2, 3)); Thread.sleep(1000);
        var names = List.of("BytesInPerSec", "ReplicationBytesInPerSec", "BytesOutPerSec", "ReplicationBytesOutPerSec"); var before = new ArrayList<Double>(); for (String n : names) before.add(sum(n));
        try (var p = producer("linger.ms", 5)) { for (int i = 0; i < 50_000; i++) p.send(new ProducerRecord<>(topic, 0, "A:R" + i, "x".repeat(400))); }
        for (String who : List.of("보상", "통계", "지도")) try (var c = consumer(group(who.equals("보상") ? "rewards" : who.equals("통계") ? "stats" : "map"))) { c.subscribe(List.of(topic)); take(c, 50_000); }
        Thread.sleep(1500); var after = new ArrayList<Double>(); for (String n : names) after.add(sum(n));
        double in = after.get(0) - before.get(0);
        say("%s%s%s", wide("브로커 세 대의 합", 30), wide("잰 값", 12), "들어온 양의 몇 배");
        var labels = List.of("앱 → 브로커", "팔로워가 받아 옴", "브로커 → 읽는 그룹 셋", "리더가 팔로워에게 줌");
        for (int i = 0; i < 4; i++) { double v = after.get(i) - before.get(i); say("%s%s%.1f배", wide(labels.get(i), 30), wide("%.1fMB".formatted(v), 12), v / in); }
    }
}
