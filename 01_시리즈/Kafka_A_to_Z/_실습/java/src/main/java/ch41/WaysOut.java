package ch41;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.List;

/** 3번이 ISR에서 빠지는 길. 빠지기까지 걸린 시간과 돌아오기까지 걸린 시간을 재요. */
public class WaysOut {
    public static void main(String[] args) throws Exception {
        String topic = placed("ways-out", List.of(1, 2, 3), "min.insync.replicas=2");
        try (var p = producer(); var w = new Watch(topic, 1, 2)) {
            for (int i = 0; i < 5; i++) send(p, topic, 0, "A:R1", "E" + i);
            if (args.length == 0) say("%s%s돌아오기까지", wide("3번에게 일어난 일", 30), wide("ISR에서 빠지기까지", 22));
            for (String how : args.length == 0 ? List.of("stop", "kill", "pause") : List.of(args)) {
                onlyBroker(3, topic); Thread.sleep(2500);
                try (var one = producer("acks", "1", "enable.idempotence", "false")) {
                    send(one, topic, 0, "A:R1", "warm");              // 리더의 주소를 미리 알아 둬요. 멈춘 3번에게 물으면 30초를 기다려요
                    long t = System.nanoTime(); cluster(how, "3");
                    send(one, topic, 0, "A:R1", "more");              // 3번이 못 가져간 것이 하나 생겨요
                    await(60, "빠지기", () -> w.isr().size() == 2); double gone = (System.nanoTime() - t) / 1e9;
                    t = System.nanoTime(); cluster(how.equals("pause") ? "resume" : "boot", "3");
                    await(60, "돌아오기", () -> w.isr().size() == 3);
                    String name = switch (how) { case "stop" -> "차례대로 껐어요(SIGTERM)"; case "kill" -> "갑자기 죽었어요(SIGKILL)"; default -> "멈칫했어요(SIGSTOP)"; };
                    say("%s%s%.0f초 안", wide(name, 30), wide(String.format("%.1f초", gone), 22), Math.ceil((System.nanoTime() - t) / 1e9));
                }
            }
        }
    }
}
