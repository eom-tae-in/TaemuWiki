package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;

/** 복제본은 셋. 최소 ISR 1, 2, 3인 토픽에 0대, 1대, 2대를 꺼 가며 써 봐요. 컨트롤러는 따로라 셋 다 켜져 있어요(ROLES=split). */
public class Grid {
    public static void main(String[] args) throws Exception {
        var topics = new TreeMap<Integer, String>();
        for (int min : List.of(1, 2, 3)) topics.put(min, placed("min" + min, List.of(3, 2, 1), "min.insync.replicas=" + min));
        for (int down = 0; down < 3; down++) {
            if (down > 0) { cluster("stop", "" + down); int left = 3 - down; for (String t : topics.values()) await(30, "ISR " + left, () -> isr(t).size() == left); }
            say("%n[%d대 꺼짐, ISR %s]", down, isr(topics.get(2)));
            say("%s%s%s%s", wide("최소 ISR", 10), wide("acks=all로 쓰기", 28), wide("acks=1로 쓰기", 16), "읽히는 것");
            for (int min : topics.keySet()) {
                String t = topics.get(min), a = write(t, "all", "A" + down), b = write(t, "1", "B" + down); Thread.sleep(300);
                say("%s%s%s%s", wide(min, 10), wide(a, 28), wide(b, 16), all(t).stream().map(r -> r.value()).toList());
            }
        }
        cluster("boot", "1", "2");
        for (String t : topics.values()) await(60, "ISR 3", () -> isr(t).size() == 3);
    }
    // #region write
    static String write(String topic, String acks, String value) {
        try (var p = producer("acks", acks, "retries", 0, "enable.idempotence", "false", "linger.ms", 0)) {
            return "성공 " + send(p, topic, 0, "A:R1", value).offset();
        } catch (Exception e) { return why(e); }
    }
    // #endregion
}
