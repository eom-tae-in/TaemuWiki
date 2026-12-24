package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

/** 3번이 멈칫하면 세 복제본의 끝, 하이 워터마크, ISR이 저마다 언제 바뀌는지 지켜봐요. */
public class ThreeEnds {
    static long began; static String last = "";

    public static void main(String[] args) throws Exception {
        String topic = placed("ends", java.util.List.of(1, 2, 3), "min.insync.replicas=2"); onlyBroker(3, topic);
        try (var p = producer("acks", "1", "enable.idempotence", "false", "linger.ms", 0); var w = new Watch(topic, 1, 2)) {
            for (int i = 0; i < 3; i++) send(p, topic, 0, "A:R1", "E" + i);
            await(10, "모두 3", () -> diskEnd(3, topic) == 3 && w.high() == 3);
            say("%s1번 끝  2번 끝  3번 끝  하이 워터마크  ISR", wide("초", 7));
            began = System.nanoTime(); look(w, topic); Thread.sleep(1500);
            // #region freeze
            cluster("pause", "3");                          // 3번이 멈칫해요
            Thread.sleep(700);
            for (int i = 3; i < 5; i++)
                send(p, topic, 0, "A:R1", "E" + i);         // acks=1로 두 건 더, 모두 성공
            // #endregion
            say("(3번이 멈칫. acks=1로 E3, E4 성공)"); began = System.nanoTime();
            while (w.isr().size() == 3) { look(w, topic); Thread.sleep(100); }
            Thread.sleep(300); look(w, topic);
            cluster("resume", "3"); say("(3번을 녹여요)"); began = System.nanoTime();
            while (w.isr().size() < 3) { look(w, topic); Thread.sleep(20); }
            Thread.sleep(300); look(w, topic);
        }
    }

    static void look(Watch w, String topic) throws Exception {
        String now = String.format("%-7d %-7d %-7d %-14d %s", diskEnd(1, topic), diskEnd(2, topic), diskEnd(3, topic), w.high(), w.isr());
        if (now.equals(last)) return;
        last = now; say("%-6.1f %s", (System.nanoTime() - began) / 1e9, now);
    }
}
