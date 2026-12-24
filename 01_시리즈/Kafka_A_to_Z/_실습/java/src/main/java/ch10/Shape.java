package ch10;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.locks.LockSupport;
import org.apache.kafka.clients.producer.*;

/** 설정은 기본값 그대로 두고 레코드의 크기와 파티션 수만 바꿔요. */
public class Shape {
    public static void main(String[] args) throws Exception {
        int[] bytes = {100, 1_000, 10_000}, partitions = {1, 10, 50};
        for (int i = 0; i < 3; i++) for (int b : bytes) big(b);                                  // 몸 풀기
        for (int b : bytes) { var all = new ArrayList<double[]>(); for (int i = 0; i < 5; i++) all.add(big(b)); all.sort(Comparator.comparingDouble(r -> r[0])); var r = all.get(2); say("레코드 %,6d바이트 → %,9.0f건/초, %4.0fMB/초, 한 묶음에 %3.0f건", b, r[0], r[1], r[2]); }
        spread(1);
        for (int p : partitions) say("파티션 %2d개, 1초에 500건 → 한 묶음에 %.1f건, 요청 하나에 묶음 %.1f개", p, spread(p), perRequest);
    }

    static double[] big(int bytes) throws Exception {
        String topic = topic("shape", 1); int count = 20_000_000 / bytes; var random = new Random(6);
        var values = new String[1000]; for (int i = 0; i < values.length; i++) { var s = new StringBuilder(); while (s.length() < bytes) s.append((char) ('a' + random.nextInt(26))); values[i] = s.toString(); }
        try (var producer = producer()) {
            producer.partitionsFor(topic); long t0 = System.nanoTime();
            for (int i = 0; i < count; i++) producer.send(new ProducerRecord<>(topic, 0, null, values[i % 1000]));
            producer.flush(); double s = (System.nanoTime() - t0) / 1e9;
            check(end(topic, 0) == count, "건수가 달라요");
            return new double[] {count / s, count / s * bytes / 1e6, OneByOne.metric(producer, "records-per-request-avg")};
        }
    }

    static double perRequest;
    static double spread(int partitions) throws Exception {
        String topic = topic("spread", partitions);
        try (var producer = producer()) {
            producer.partitionsFor(topic); long t0 = System.nanoTime();
            for (int i = 0; i < 1000; i++) {
                while (System.nanoTime() < t0 + i * 2_000_000L) LockSupport.parkNanos(100_000);
                producer.send(new ProducerRecord<>(topic, i % partitions, "A:R" + i, "x".repeat(200)));
            }
            producer.flush();
            long bytes = 0; for (int p = 0; p < partitions; p++) bytes += size(topic, p);
            double batches = bytes / OneByOne.metric(producer, "batch-size-avg"), requests = 1000 / OneByOne.metric(producer, "records-per-request-avg");
            perRequest = batches / requests; return 1000 / batches;
        }
    }
}
