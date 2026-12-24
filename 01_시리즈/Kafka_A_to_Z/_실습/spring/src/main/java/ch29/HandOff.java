package ch29;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;

/** 다른 스레드에 일을 넘기고 반환해요. 끝나기 전에 죽으면 어떻게 되는지, 결과를 돌려주면 무엇이 달라지는지 봐요. */
public class HandOff {
    static final ExecutorService workers = Executors.newFixedThreadPool(2);
    static final java.util.concurrent.atomic.AtomicInteger received = new java.util.concurrent.atomic.AtomicInteger();
    static Pg pg;

    // #region forget
    @EnableAutoConfiguration
    static class Forget {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) {
            workers.submit(() -> pay(r));          // 넘기고 바로 반환해요
        }
    }
    // #endregion

    // #region track
    @EnableAutoConfiguration
    static class Track {
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        CompletableFuture<Void> on(ConsumerRecord<String, String> r) {
            return CompletableFuture.runAsync(() -> pay(r), workers);     // 결과를 돌려줘요
        }
    }
    // #endregion

    static void pay(ConsumerRecord<String, String> r) {
        received.incrementAndGet();
        try { Thread.sleep(300); Rewards.apply(pg, Rewards.Event.of(r)); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static void app(String[] a) throws Exception {
        Class<?> config = a[1].equals("forget") ? Forget.class : Track.class;
        String topic = a[2], group = a[3]; pg = Pg.of(a[4]); boolean die = a[5].equals("die");
        var app = new SpringApplicationBuilder(config).run("--topic=" + topic, "--group=" + group, "--spring.kafka.consumer.properties.session.timeout.ms=6000");
        if (die) {
            await(20, "네 건 지급", () -> pg.number("SELECT count(*) FROM payout") >= 4);
            Thread.sleep(50);
            say("  죽기 직전: 저장된 위치 %s, 지급 %d건", saved(group, topic, 0), pg.number("SELECT count(*) FROM payout"));
            System.out.flush(); Runtime.getRuntime().halt(1);
        }
        Thread.sleep(6000);
        say("  다시 켠 뒤 6초: 새로 받은 것 %d건, 저장된 위치 %s, 지급 %d건", received.get(), saved(group, topic, 0), pg.number("SELECT count(*) FROM payout"));
        app.close(); workers.shutdown();
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args); return; }
        for (String way : List.of("forget", "track")) try (var db = new Pg("handoff", "rewards")) {
            String topic = topic("handoff", 1), group = group("handoff");
            try (var p = producer()) { for (int i = 1; i <= 10; i++) send(p, topic, 0, "A:R" + i, "E" + i + ",200"); }
            say(way.equals("forget") ? "[넘기고 반환]" : "[결과(Future)를 돌려줌]");
            for (String step : List.of("die", "stay")) {
                var p = spawn(HandOff.class, "app", way, topic, group, db.schema, step);
                p.getInputStream().transferTo(System.out); p.waitFor();
            }
            say("  반납 10건 중 지급 안 된 것 %d건%n", 10 - db.number("SELECT count(*) FROM payout"));
        }
        System.exit(0);
    }
}
