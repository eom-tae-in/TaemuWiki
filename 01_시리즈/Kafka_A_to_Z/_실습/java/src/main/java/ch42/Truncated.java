package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.List;

/** 옛 리더에게만 있던 레코드가, 돌아온 뒤 디스크에서 잘려 나가요. 번호는 같은데 내용이 바뀌어요. */
public class Truncated {
    public static void main(String[] args) throws Exception {
        String topic = placed("truncated", List.of(1, 2, 3), "min.insync.replicas=2");
        try (var one = producer("acks", "1", "enable.idempotence", "false", "retries", 0)) {
            send(one, topic, 0, "A:R1", "E1"); await(10, "복제", () -> diskEnd(2, topic) == 1 && diskEnd(3, topic) == 1); Thread.sleep(700);
            cluster("pause", "2", "3"); Thread.sleep(700);
            say("acks=1로 E2 → 성공, 오프셋 %d", send(one, topic, 0, "A:R1", "E2").offset());
        }
        cluster("kill", "1"); cluster("resume", "2", "3");
        await(60, "새 리더", () -> isr(topic).get(0) > 1 && isr(topic).size() == 2);
        try (var p = producer()) { say("새 리더 %d번에 E3 → 성공, 오프셋 %d%n", isr(topic).get(0), send(p, topic, 0, "A:R1", "E3").offset()); }
        look("1번이 돌아오기 전", topic);
        cluster("boot", "1"); await(60, "ISR 3", () -> isr(topic).size() == 3);
        look("1번이 돌아온 뒤", topic);
    }
    static void look(String when, String topic) throws Exception {
        say("[%s의 디스크]", when);
        for (int n : List.of(1, 2)) { say("%d번", n); disk(n, topic).forEach(r -> say("  오프셋 %d  %s  %d대", r.offset(), r.value(), r.epoch())); }
    }
}
