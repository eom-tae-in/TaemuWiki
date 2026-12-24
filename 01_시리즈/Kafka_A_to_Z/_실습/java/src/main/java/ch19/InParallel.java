package ch19;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** 파티션 하나의 400건(자전거 40대 × 상태 10번, 한 건에 5ms쯤, 네 대씩 몰려서 들어와요)을 세 방법으로 처리해요. 이어서 도중에 한 명을 더 넣어 봐요. */
public class InParallel {
    public static void main(String[] args) throws Exception {
        for (Object[] m : new Object[][] {{"한 줄로", 1, true}, {"여덟이 아무거나", 8, false}, {"여덟이 키마다 한 줄", 8, true}}) order((String) m[0], (int) m[1], (boolean) m[2]);
        handOver(0); handOver(5000);
    }

    static void order(String name, int workers, boolean byKey) throws Exception {
        String topic = topic("lanes", 1);
        try (var p = producer("linger.ms", 5)) { for (int g = 0; g < 40; g += 4) for (int v = 1; v <= 10; v++) for (int b = g; b < g + 4; b++) p.send(new ProducerRecord<>(topic, "A:B" + b, Integer.toString(v))); }
        var last = new ConcurrentHashMap<String, Integer>(); var wrong = ConcurrentHashMap.<String>newKeySet(); var n = new java.util.concurrent.atomic.AtomicInteger();
        long t0 = System.nanoTime(); int most;
        try (var w = new Workers(topic, group("lanes"), workers, 100, byKey, 5000, r -> {
            Thread.sleep(2 + r.offset() * 7919 % 7);                                     // 2~8ms. 걸리는 시간이 조금씩 달라요
            int version = Integer.parseInt(r.value());
            last.compute(r.key(), (k, old) -> { if (old != null && old > version) { wrong.add(k); } return version; });
            n.incrementAndGet();
        })) { await(30, "모두 처리", () -> n.get() == 400); most = w.most; }
        say("%s → %.1f초, 동시에 맡은 것 최대 %d건, 상태가 거꾸로 간 자전거 %d대", name, (System.nanoTime() - t0) / 1e9, most, wrong.size());
    }

    static void handOver(long drain) throws Exception {
        String topic = topic("workers-move", 2), group = group("workers-move");
        try (var p = producer("linger.ms", 5)) { for (int i = 0; i < 2400; i++) p.send(new ProducerRecord<>(topic, i % 2, "A:B" + i % 97, "E" + i)); }
        var times = new ConcurrentHashMap<String, Integer>();
        Workers.Work work = r -> { Thread.sleep(15); times.merge(r.value(), 1, Integer::sum); };
        try (var one = new Workers(topic, group, 8, 100, true, drain, work)) {
            Thread.sleep(800);
            try (var two = new Workers(topic, group, 8, 100, true, drain, work)) { await(40, "모두 처리", () -> times.size() == 2400); }
        }
        say("도중에 한 명이 더 옴, %s → 2,400건 중 두 번 처리 %d건", drain == 0 ? "기다리지 않음" : "맡은 일이 끝나길 기다림", times.values().stream().filter(x -> x > 1).count());
    }
}
