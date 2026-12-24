package ch45;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 브로커가 2초 동안 멈췄어요. 답을 기다렸다 다음 것을 보내는 부하기는 그 2초를 한 건으로만 세요. */
public class HonestLoad {
    static final int RATE = 100, SECONDS = 12;

    static void freeze() {
        var t = new Thread(() -> { try {
            Thread.sleep(5000); new ProcessBuilder("kill", "-STOP", System.getenv("BROKER_PID")).start().waitFor();
            Thread.sleep(2000); new ProcessBuilder("kill", "-CONT", System.getenv("BROKER_PID")).start().waitFor();
        } catch (Exception e) { throw new IllegalStateException(e); } });
        t.start();
    }
    static void show(String how, List<Double> ms) {
        var v = ms.stream().sorted().toList(); int n = v.size();
        say("%s%s%s%s%s%d건", wide(how, 30), wide("%,d건".formatted(n), 10), wide("%.0fms".formatted(v.get(n / 2)), 8), wide("%,.0fms".formatted(v.get((int) (n * 0.99))), 11), wide("%,.0fms".formatted(v.getLast()), 11), v.stream().filter(x -> x > 100).count());
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("load", 1);
        try (var p = producer("linger.ms", 0)) {
            for (int i = 0; i < 300; i++) send(p, topic, 0, "A:R" + i, "몸풀기");
            say("%s%s%s%s%s%s", wide("부하를 준 방법", 30), wide("보낸 것", 10), wide("p50", 8), wide("p99", 11), wide("가장 긺", 11), "0.1초를 넘긴 것");

            // #region closed
            var closed = new ArrayList<Double>(); freeze();
            long end = System.nanoTime() + SECONDS * 1_000_000_000L;
            while (System.nanoTime() < end) {
                long t = System.nanoTime();
                p.send(new ProducerRecord<>(topic, "A:R1", "E1")).get();       // 답이 와야 다음 것을 보내요
                closed.add((System.nanoTime() - t) / 1e6);
                Thread.sleep(1000 / RATE);
            }
            // #endregion
            show("답을 받고 다음 것을 보냄", closed);

            // #region open
            var open = new ConcurrentLinkedQueue<Double>(); freeze();
            long start = System.nanoTime();
            for (int i = 0; i < RATE * SECONDS; i++) {
                long due = start + i * 1_000_000_000L / RATE;                  // 손님은 정해진 때에 와요
                while (System.nanoTime() < due) Thread.sleep(1);
                p.send(new ProducerRecord<>(topic, "A:R1", "E1"),
                        (m, e) -> open.add((System.nanoTime() - due) / 1e6));
            }
            p.flush();
            // #endregion
            show("정해진 때마다 보냄", new ArrayList<>(open));
        }
    }
}
