package ch07;

import static lab.Lab.*;

import java.util.List;
import java.util.concurrent.ExecutionException;

/** 지급 이력을 손님 번호로 묶어 정리 토픽에 담으면 앞의 지급이 사라져요. */
public class LedgerCompacted {
    public static void main(String[] args) throws Exception {
        keep("손님 번호(A:U1)를 키로", new String[] {"A:U1", "A:U1", "A:U1"}, 1);
        keep("대여 번호를 키로", new String[] {"A:R1", "A:R2", "A:R3"}, 3);
        String topic = topic("no-key", 1, Compact.FAST);
        try (var p = producer("retries", 0)) { send(p, topic, 0, null, "R4,200"); }
        catch (ExecutionException e) { say("키 없이 보내면 → %s", e.getCause().getClass().getSimpleName()); }
    }

    static void keep(String name, String[] keys, int left) throws Exception {
        String topic = topic("ledger", 1, Compact.FAST);
        try (var p = producer()) {
            var values = List.of("R1,200", "R2,200", "R3,200");
            for (int i = 0; i < 3; i++) send(p, topic, 0, keys[i], values.get(i));
            Compact.roll(p, topic);
            if (left < 3) await(40, "로그 정리", () -> all(topic).size() == left + 1);
            else for (int i = 0; i < 4; i++) { Compact.roll(p, topic); Thread.sleep(600); }
        }
        var rows = all(topic).stream().filter(r -> !r.key().equals("roll")).toList();
        say("%s → 남은 지급 %d건, 합계 %d점 (실제 지급 600점)", name, rows.size(), rows.stream().mapToInt(r -> Integer.parseInt(r.value().split(",")[1])).sum());
    }
}
