package ch42;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.List;

/** 리더가 적은 뒤에 ISR이 줄면, 실패라고 답했는데 로그에는 남아요. */
public class AfterAppend {
    public static void main(String[] args) throws Exception {
        String topic = placed("append", List.of(1, 2, 3), "min.insync.replicas=3"); onlyBroker(3, topic);
        // #region send
        try (var p = producer("acks", "all", "retries", 0,
                "enable.idempotence", "false", "request.timeout.ms", 15_000);
             var w = new Watch(topic, 1, 2)) {
            send(p, topic, 0, "A:R1", "E1,200");
            cluster("pause", "3");                                 // ISR은 아직 셋이라 리더는 받아 적어요
            Thread.sleep(700);
            String told; long t = System.nanoTime();
            try { told = "성공 " + send(p, topic, 0, "A:R1", "E2,200").offset(); }
            catch (Exception e) { told = why(e); }
            // #endregion
            say("E2를 보낸 답      %s (%.0f초 뒤), ISR %s", told, (System.nanoTime() - t) / 1e9, w.isr());
            say("1번, 2번 디스크   %s, %s", disk(1, topic), disk(2, topic));
            say("소비자가 보는 끝  %d", w.high());
            cluster("resume", "3"); await(60, "ISR 3", () -> w.isr().size() == 3); await(10, "끝", () -> w.high() == 2);
            say("%n3번이 돌아온 뒤 소비자가 읽은 것  %s", all(topic).stream().map(r -> r.value()).toList());
            say("앱이 실패로 알고 다시 보내면       오프셋 %d", send(p, topic, 0, "A:R1", "E2,200").offset());
            say("소비자가 읽은 것                   %s", all(topic).stream().map(r -> r.value()).toList());
        }
    }
}
