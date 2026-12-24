package ch09;

import static lab.Lab.*;

import java.util.List;
import java.util.concurrent.ExecutionException;

/** 따라오는 두 대가 멈칫한 사이에 보내고, 곧바로 리더가 죽어요. 브로커 세 대가 필요해요. */
public class LeaderOnly {
    public static void main(String[] args) throws Exception {
        for (String acks : List.of("1", "all")) {
            String topic = placed("leader-only", List.of(1, 2, 3), "min.insync.replicas=2");
            String told;
            try (var producer = producer("acks", acks, "enable.idempotence", "false", "retries", 0, "linger.ms", 0, "request.timeout.ms", 2000, "delivery.timeout.ms", 2500)) {
                send(producer, topic, 0, "A:R1", "E1");
                await(10, "복제", () -> isr(topic).size() == 3);
                Thread.sleep(700);
                // #region lose
                cluster("pause", "2", "3");                        // 따라오는 두 대가 멈칫해요
                Thread.sleep(700);                                 // 이미 걸어 둔 가져가기가 끝날 때까지 // 기록
                try { told = "성공, 오프셋 " + send(producer, topic, 0, "A:R2", "E2").offset(); }
                catch (ExecutionException e) { told = e.getCause().getClass().getSimpleName(); }
                cluster("kill", "1");                              // 리더가 갑자기 죽어요
                cluster("resume", "2", "3");
                // #endregion
            }
            await(40, "새 리더", () -> isr(topic).get(0) > 1);
            say("acks=%-3s  E2를 보낸 답: %s", acks, told);
            say("          새 리더 %d번에 남은 것: %s", isr(topic).get(0), all(topic).stream().map(r -> r.value()).toList());
            cluster("boot", "1");
            await(60, "1번 복귀", () -> isr(topic).size() == 3);
        }
    }
}
