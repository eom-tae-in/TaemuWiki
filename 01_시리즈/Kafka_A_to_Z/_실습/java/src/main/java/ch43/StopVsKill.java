package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 리더인 브로커를 차례대로 끈 때와 갑자기 죽인 때, 보내기가 얼마나 멈추는지 재요. */
public class StopVsKill {
    public static void main(String[] args) throws Exception {
        String topic = placed("stop-kill", List.of(1, 2, 3), "min.insync.replicas=2");
        say("%s%s%s실패", wide("1번(리더)을", 26), wide("가장 길게 기다린 답", 22), wide("평소의 답", 14));
        for (String how : List.of("stop", "kill")) {
            onlyBroker(1, topic); await(20, "1번이 리더", () -> isr(topic).get(0) == 1);
            var stop = new AtomicBoolean(); var took = new ArrayList<Double>(); int[] failed = {0};
            var sender = new Thread(() -> {
                // #region send
                try (var p = producer("linger.ms", 0)) {           // 나머지는 기본 설정
                    while (!stop.get()) {
                        long t = System.nanoTime();
                        try { send(p, topic, 0, "A:R1", "E"); } catch (Exception e) { failed[0]++; }
                        took.add((System.nanoTime() - t) / 1e6);
                        Thread.sleep(2);
                    }
                } catch (InterruptedException e) { }
                // #endregion
            });
            sender.setDaemon(true); sender.start(); Thread.sleep(3000);
            cluster(how, "1"); Thread.sleep(12_000); stop.set(true); sender.join();
            cluster("boot", "1"); await(60, "ISR 3", () -> isr(topic).size() == 3);
            Collections.sort(took);
            say("%s%s%s%d건", wide(how.equals("stop") ? "차례대로 끔(SIGTERM)" : "갑자기 죽임(SIGKILL)", 26), wide(String.format("%.0f ms", took.getLast()), 22), wide(String.format("%.0f ms", took.get(took.size() / 2)), 14), failed[0]);
        }
    }
}
