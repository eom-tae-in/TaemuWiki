package ch43;

import static lab.Lab.*;
import static lab.Trio.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.kafka.common.*;

/** 세 대를 하나씩 껐다 켜요. ISR이 다시 셋이 될 때까지 기다린 때와, 프로세스가 뜬 것만 보고 다음 대를 끈 때를 견줘요. */
public class Rolling {
    public static void main(String[] args) throws Exception {
        for (boolean patient : new boolean[] {true, false}) {
            String topic = placed("rolling", List.of(1, 2, 3), "min.insync.replicas=2");
            onlyBroker(1, topic);
            var stop = new AtomicBoolean(); var ok = new ArrayList<String>(); var bad = new ArrayList<String>(); double[] worst = {0}, lastOk = {System.nanoTime() / 1e9};
            var sender = new Thread(() -> {
                // 화면 앞의 손님은 3초를 넘게 못 기다린다고 쳐요
                try (var p = producer("linger.ms", 0, "request.timeout.ms", 1000, "delivery.timeout.ms", 3000, "max.block.ms", 3000)) {
                    for (int i = 0; !stop.get(); i++) {
                        String v = "E" + i;
                        try { send(p, topic, 0, "A:R1", v); ok.add(v); double now = System.nanoTime() / 1e9; worst[0] = Math.max(worst[0], now - lastOk[0]); lastOk[0] = now; } catch (Exception e) { bad.add(why(e)); }
                        Thread.sleep(5);
                    }
                } catch (InterruptedException e) { }
            });
            sender.setDaemon(true); sender.start(); Thread.sleep(2000); long t = System.nanoTime();
            // #region roll
            for (int node : List.of(1, 2, 3)) {
                cluster("stop", "" + node);
                cluster("launch", "" + node);                    // 프로세스를 켜기만 해요
                if (patient) await(60, "ISR 3", () -> isr(topic).size() == 3);
                else Thread.sleep(1000);                         // 프로세스가 떴으니 됐다고 봐요
            }
            // #endregion
            for (int n : List.of(1, 2, 3)) cluster("boot", "" + n);
            double all = (System.nanoTime() - t) / 1e9;
            await(90, "모두 돌아오기", () -> isr(topic).size() == 3); Thread.sleep(1500); stop.set(true); sender.join();
            var kinds = new TreeMap<String, Integer>(); bad.forEach(b -> kinds.merge(b, 1, Integer::sum));
            var there = new HashSet<>(all(topic).stream().map(r -> r.value()).toList());
            say("%n[%s] %.0f초 걸림", patient ? "ISR 3을 기다리고 다음으로" : "프로세스가 뜨면 다음으로", all);
            say("  %s, 답이 없던 가장 긴 시간 %.1f초", kinds.isEmpty() ? "실패 0건" : "실패 " + kinds, worst[0]);
            say("  성공이라고 들은 것 가운데 토픽에 없는 것 %d건", ok.stream().filter(v -> !there.contains(v)).count());
        }
    }
}
