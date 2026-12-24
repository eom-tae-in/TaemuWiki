package moduta;

import static moduta.Db.*;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;

/** 처리가 너무 오래 걸리면 Kafka는 그 소비자가 죽었다고 보고 같은 것을 다른 소비자에게 줘요. */
class SlowConsumer {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("event.sql"); var topic = Topic.fresh("slow", 1); topic.send("R1", new Reward("A", "E1", "R1", "RETURN", 200, 8).body()); var x = new Rewards(db);
            var got = new CountDownLatch(1); var go = new CountDownLatch(1);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var a = pool.submit(() -> {
                    try (var c = Topic.consumer("g-" + topic.name, "max.poll.interval.ms", 2000)) {
                        c.subscribe(List.of(topic.name)); ConsumerRecords<String, String> r; do r = c.poll(Duration.ofMillis(200)); while (r.isEmpty());
                        got.countDown(); go.await();                                   // 2초보다 오래 걸리는 일
                        var result = x.accept(Reward.of(r.iterator().next().value()));
                        try { c.commitSync(); return result + ", 위치 적기 성공"; } catch (CommitFailedException e) { return result + ", 위치 적기 실패(CommitFailedException)"; }
                    }
                });
                got.await();
                var b = pool.submit(() -> {
                    try (var c = Topic.consumer("g-" + topic.name)) {
                        c.subscribe(List.of(topic.name)); ConsumerRecords<String, String> r; do r = c.poll(Duration.ofMillis(200)); while (r.isEmpty());
                        var result = x.accept(Reward.of(r.iterator().next().value())); c.commitSync(); return result + ", 위치 적기 성공";
                    }
                });
                say("A가 오래 걸리는 사이 B도 같은 이벤트를 받음: %s", b.get(30, TimeUnit.SECONDS)); go.countDown();
                say("늦게 끝낸 A: %s", a.get(30, TimeUnit.SECONDS)); say("잔액 %,d", x.balance()); must(x.balance() == 1200, "한 번");
            }
        });
    }
}
