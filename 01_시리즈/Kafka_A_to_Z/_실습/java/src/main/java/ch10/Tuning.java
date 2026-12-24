package ch10;

import static lab.Lab.*;

import java.lang.management.ManagementFactory;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import org.apache.kafka.clients.producer.*;

/** 같은 입력(반납 JSON, 약 240바이트)을 설정 하나씩만 바꿔 보내요. 돌아가며 여러 번 재서 가운뎃값을 써요. */
public class Tuning {
    static final int MANY = 100_000, FEW = 1_000;
    static String[] values;
    record Result(double perSecond, double p50, double p99, double perRequest, double requests, double mb, double cpu) {}

    public static void main(String[] args) throws Exception {
        var random = new Random(6);
        values = new String[MANY];
        for (int i = 0; i < MANY; i++) values[i] = "{\"eventId\":\"" + new UUID(random.nextLong(), random.nextLong()) + "\",\"eventType\":\"RideReturned\",\"schemaVersion\":1,\"tenantId\":\"" + "AB".charAt(random.nextInt(2)) + "\",\"rideId\":\"R" + random.nextInt(1_000_000)
                + "\",\"bikeId\":\"B" + random.nextInt(5000) + "\",\"bikeVersion\":" + random.nextInt(900) + ",\"occurredAt\":\"2026-12-01T10:" + (10 + random.nextInt(50)) + ":00+09:00\",\"correlationId\":\"c-" + random.nextInt(99999) + "\"}";
        String[][] rows = args[0].equals("rush")
            ? new String[][] {{}, {"linger.ms=0"}, {"linger.ms=50"}, {"batch.size=1000"}, {"batch.size=131072", "linger.ms=20"}, {"compression.type=lz4"}, {"compression.type=zstd"}, {"compression.type=gzip"}}
            : new String[][] {{"linger.ms=0"}, {}, {"linger.ms=50"}, {"linger.ms=50", "batch.size=131072"}};
        boolean rush = args[0].equals("rush");
        int warm = rush ? 3 : 1, rounds = rush ? 7 : 3;                     // 설정들을 돌아가며 재서, 먼저 잰 쪽이 손해 보지 않게 해요
        var results = new ArrayList<List<Result>>();
        for (var row : rows) results.add(new ArrayList<>());
        for (int round = 0; round < warm + rounds; round++)
            for (int i = 0; i < rows.length; i++) { var one = once(rows[i], rush); if (round >= warm) results.get(i).add(one); }
        for (int i = 0; i < rows.length; i++) {
            var row = rows[i]; var all = results.get(i);
            all.sort(Comparator.comparingDouble(rush ? Result::perSecond : Result::p50));
            var r = all.get(rounds / 2);
            String name = row.length == 0 ? "기본값" : String.join(", ", row);
            if (rush) say("%-34s | %,7.0f건/초 | 요청 %,6.0f개, 묶음 %,5.0f건 | %5.1fMB | CPU %.2f초", name, r.perSecond, r.requests, r.perRequest, r.mb, r.cpu);
            else say("%-34s | p50 %5.1fms | p99 %5.1fms | 요청 %,5.0f개", name, r.p50, r.p99, r.requests);
        }
    }

    static Result once(String[] settings, boolean rush) throws Exception {
        String topic = topic("tuning", 1);
        int count = rush ? MANY : FEW;
        var config = new ArrayList<Object>();
        for (String s : settings) config.addAll(List.of(s.split("=")));
        var os = (com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        var latency = new long[count]; var failed = new AtomicInteger();
        try (var producer = producer(config.toArray())) {
            producer.partitionsFor(topic);
            long cpu = os.getProcessCpuTime(), t0 = System.nanoTime();
            for (int i = 0; i < count; i++) {
                if (!rush) while (System.nanoTime() < t0 + i * 2_000_000L) LockSupport.parkNanos(100_000);        // 1초에 500건
                final int n = i; long at = System.nanoTime();
                producer.send(new ProducerRecord<>(topic, 0, "A:R" + i, values[i]), (where, error) -> { latency[n] = System.nanoTime() - at; if (error != null) failed.incrementAndGet(); });
            }
            producer.flush();
            double seconds = (System.nanoTime() - t0) / 1e9; cpu = os.getProcessCpuTime() - cpu;
            check(failed.get() == 0, "실패가 있어요"); check(end(topic, 0) == count, "건수가 달라요");
            Arrays.sort(latency);
            double requests = count / OneByOne.metric(producer, "records-per-request-avg");
            return new Result(count / seconds, latency[count / 2] / 1e6, latency[count * 99 / 100] / 1e6, OneByOne.metric(producer, "records-per-request-avg"), requests, size(topic, 0) / 1e6, cpu / 1e9);
        }
    }
}
