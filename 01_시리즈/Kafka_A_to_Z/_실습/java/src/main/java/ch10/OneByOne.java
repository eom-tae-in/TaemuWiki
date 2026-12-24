package ch10;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.Future;
import org.apache.kafka.clients.producer.*;

/** 300건을 한 건씩 기다리며 보내기와, 모두 맡긴 뒤 한꺼번에 확인하기. */
public class OneByOne {
    public static void main(String[] args) throws Exception {
        run(5, true, true); run(0, true, true); run(5, false, true);          // 몸 풀기
        run(5, true, false); run(0, true, false); run(5, false, false);
    }

    static void run(int linger, boolean oneByOne, boolean warm) throws Exception {
        String topic = topic("one-by-one", 1);
        try (var producer = producer("linger.ms", linger)) {
            producer.partitionsFor(topic);
            long t0 = System.nanoTime();
            // #region wait
            var waiting = new ArrayList<Future<?>>();
            for (int i = 0; i < 300; i++) {
                var future = producer.send(new ProducerRecord<>(topic, "A:R" + i, "E" + i));
                if (oneByOne) future.get(); else waiting.add(future);
            }
            for (var future : waiting) future.get();          // 답은 빠짐없이 확인해요
            // #endregion
            double ms = (System.nanoTime() - t0) / 1e6;
            if (!warm) say("%s, linger.ms=%d → 모두 %,.0fms, 한 묶음에 평균 %.0f건", oneByOne ? "한 건씩 기다림" : "맡기고 나중에 확인", linger, ms, metric(producer, "records-per-request-avg"));
        }
    }
    static double metric(Producer<?, ?> p, String name) {
        return p.metrics().entrySet().stream().filter(e -> e.getKey().name().equals(name) && e.getKey().group().equals("producer-metrics")).mapToDouble(e -> (Double) e.getValue().metricValue()).findFirst().orElseThrow();
    }
}
