package ch24;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import lab.*;
import org.apache.kafka.clients.producer.*;

/** 반납 60건이 들어오는 동안 브로커를 2초 얼려요. 세 방법의 반납 성공 수, 빠진 사건 수, DB 연결을 쥔 시간을 재요. */
public class BrokerAway {
    static final int RIDES = 60;

    public static void main(String[] args) throws Exception {
        for (String way : List.of("트랜잭션 안에서 보내고 기다리기", "커밋 뒤 콜백에서 보내기", "편지함에 적고 릴레이가 보내기")) one(way);
    }

    static void one(String way) throws Exception {
        String topic = topic("broker-away", 1);
        try (var pg = new Pg("away", "returns");
             var producer = producer("linger.ms", 0, "request.timeout.ms", 500, "delivery.timeout.ms", 1000, "max.block.ms", 1000)) {
            for (int i = 1; i <= RIDES; i++) Returns.rent(pg, "A", "R" + i);
            producer.partitionsFor(topic); pg.tx(db -> Pg.rows(db, "SELECT 1"));
            var ok = new AtomicInteger(); var held = new LongAccumulator(Math::max, 0); var stop = new AtomicBoolean();
            var relay = new Thread(() -> { while (!stop.get()) { try { Returns.relay(pg, producer); Thread.sleep(50); } catch (Exception again) { /* 다음 바퀴에 다시 */ } } });
            if (way.startsWith("편지함")) relay.start();
            var timer = Executors.newScheduledThreadPool(1);
            timer.schedule(() -> broker("STOP"), 500, TimeUnit.MILLISECONDS);                                 // 0.5초부터
            timer.schedule(() -> broker("CONT"), 2500, TimeUnit.MILLISECONDS);                                // 2.5초까지 얼어 있어요
            try (var people = Executors.newFixedThreadPool(RIDES)) {
                for (int i = 1; i <= RIDES; i++) {
                    String ride = "R" + i;
                    people.submit(() -> {
                        try {
                            var event = new ProducerRecord<>(topic, "A:" + ride, Returns.body("E-" + ride, "A", ride));
                            long from = System.nanoTime();
                            try { pg.tx(db -> {
                                Returns.giveBack(db, "A", ride);
                                if (way.startsWith("트랜잭션")) producer.send(event).get();
                                if (way.startsWith("편지함")) Returns.put(db, topic, "E-" + ride, event.key(), event.value());
                                return null;
                            }); } finally { held.accumulate((System.nanoTime() - from) / 1_000_000); }
                            ok.incrementAndGet();
                            if (way.startsWith("커밋 뒤")) producer.send(event);
                        } catch (Exception failed) { }
                    });
                    Thread.sleep(50);
                }
            }
            producer.flush();
            if (way.startsWith("편지함")) await(20, "편지함 비우기", () -> pg.number("SELECT count(*) FROM outbox WHERE sent_at IS NULL") == 0);
            stop.set(true); timer.shutdown(); relay.join();
            var sent = new HashSet<String>(); all(topic).forEach(r -> sent.add(r.key()));
            var back = pg.rows("SELECT 'A:' || ride_id FROM ride WHERE state = 'RETURNED'");
            say("%s", way);
            say("  반납 성공 %d/%d, 사건이 빠진 반납 %d건, 반납 없이 나간 사건 %d건", ok.get(), RIDES, back.stream().filter(r -> !sent.contains(r)).count(), sent.stream().filter(k -> !back.contains(k)).count());
            say("  DB 연결을 쥔 시간 최대 %,dms", held.get());
        }
    }

    static void broker(String signal) {
        try { new ProcessBuilder("kill", "-" + signal, System.getenv("BROKER_PID")).start().waitFor(); } catch (Exception e) { throw new IllegalStateException(e); }
    }
}
