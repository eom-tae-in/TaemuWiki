package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;

/** 1번이 갑자기 죽는 순간부터 돌아올 때까지. 잠깐의 오류와 조건이 모자란 오류를 나눠서 세요. */
public class OneDown {
    static String ha, strict;
    static final Map<String, List<String>> acked = new HashMap<>();

    public static void main(String[] args) throws Exception {
        ha = placed("ha", List.of(1, 2, 3), "min.insync.replicas=2"); strict = placed("strict", List.of(1, 2, 3), "min.insync.replicas=3");
        try (var p = producer("acks", "all", "retries", 0, "enable.idempotence", "false", "linger.ms", 0, "request.timeout.ms", 1000, "delivery.timeout.ms", 1500, "max.block.ms", 1500)) {
            say("[세 대 모두 켜짐]"); look(); for (String t : List.of(ha, strict)) say("%s 쓰기: %s", name(t), write(p, t, "before"));
            cluster("kill", "1"); long t0 = System.nanoTime();
            var early = new TreeMap<String, Integer>(); var late = new TreeMap<String, Integer>(); int n = 0;
            try (var w = new Watch(ha, 2, 3); var x = new Watch(strict, 2, 3)) {
                while (w.isr().size() == 3 || x.isr().size() == 3) { for (String t : List.of(ha, strict)) early.merge(name(t) + " " + write(p, t, "during" + n++), 1, Integer::sum); }
                say("%n[1번이 죽고 새 리더가 정해지기까지 %.0f초] 모두 실패", (System.nanoTime() - t0) / 1e9); early.forEach((k, v) -> say("  %s %d번", k, v));
            }
            await(20, "자리 잡기", () -> { try { return send(p, ha, 0, "A:R1", "probe") != null; } catch (Exception e) { return false; } }); acked.get(ha).add("probe");
            say("%n[새 리더가 정해진 뒤]"); look();
            for (int i = 0; i < 5; i++) for (String t : List.of(ha, strict)) late.merge(name(t) + " " + write(p, t, "late" + i).replaceAll(",.*", ""), 1, Integer::sum);
            late.forEach((k, v) -> say("  %s %d번", k, v));
            cluster("boot", "1"); await(60, "ISR 3", () -> isr(ha).size() == 3 && isr(strict).size() == 3);
            say("%n[1번이 돌아온 뒤]"); look();
            for (String t : List.of(ha, strict)) { long before = end(t, 0); say("%s 끝 위치 %d, 쓰기: %s", name(t), before, write(p, t, "after")); }
        }
        say("%n[성공이라고 들은 것과 토픽에 있는 것]");
        for (String t : List.of(ha, strict)) { var there = all(t).stream().map(r -> r.value()).toList(); say("%s 성공 %d건, 토픽 %d건, 빠진 것 %s", name(t), acked.get(t).size(), there.size(), acked.get(t).stream().filter(v -> !there.contains(v)).toList()); }
    }
    static String name(String topic) { return wide(topic.split("-")[1], 7); }
    static void look() throws Exception { for (String t : List.of(ha, strict)) say("%s 리더 %d번, ISR %s, 최소 %s", name(t), isr(t).get(0), isr(t).stream().sorted().toList(), t == ha ? 2 : 3); }
    static String write(org.apache.kafka.clients.producer.KafkaProducer<String, String> p, String t, String value) {
        try { long at = send(p, t, 0, "A:R1", value).offset(); acked.computeIfAbsent(t, k -> new ArrayList<>()).add(value); return "성공, 오프셋 " + at; } catch (Exception e) { return why(e); }
    }
}
