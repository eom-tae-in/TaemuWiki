package ch28;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.*;

/** 적은 뒤 받는 쪽이 알아차리기까지 얼마나 걸리나요? 60건씩, 불규칙한 간격으로 적어요. */
public class Waiting {
    static final int N = 60;
    interface Send { void go(int n) throws Exception; }
    static void measure(String name, long[] seen, Send send, String cost) throws Exception {
        var random = new Random(28); long[] sent = new long[N];
        for (int i = 0; i < N; i++) { Thread.sleep(20 + random.nextInt(90)); sent[i] = System.nanoTime(); send.go(i); }
        Thread.sleep(700); var took = new ArrayList<Double>(); for (int i = 0; i < N; i++) if (seen[i] > 0) took.add((seen[i] - sent[i]) / 1e6);
        say("%-22s 가운데 %6.1fms   가장 늦은 5%% %6.1fms   %s", name, percentile(took, 50), percentile(took, 95), cost);
    }
    static void poll(long every) throws Exception {
        try (var c = open(); var w = open()) {
            script(c, "DROP TABLE IF EXISTS mail; CREATE TABLE mail(id int PRIMARY KEY, done boolean NOT NULL DEFAULT false); CREATE INDEX ON mail(id) WHERE NOT done");
            long[] seen = new long[N]; boolean[] on = {true}; int[] asked = {0};
            var t = Thread.ofPlatform().start(() -> { try {
                // #region poll
                while (on[0]) {
                    var found = rows(w, "UPDATE mail SET done = true WHERE NOT done RETURNING id");
                    asked[0]++;
                    for (var id : found) seen[Integer.parseInt(id)] = System.nanoTime();
                    if (found.isEmpty()) Thread.sleep(every);     // 없으면 쉬었다 또 물어요
                }
                // #endregion
            } catch (Exception e) { throw new IllegalStateException(e); } });
            long t0 = System.nanoTime(); measure("표를 %dms마다 보기".formatted(every), seen, n -> write(c, "INSERT INTO mail(id) VALUES (?)", n), "");
            on[0] = false; t.join(); say("%-22s DB에 초당 %.0f번 물었어요", "", asked[0] / ((System.nanoTime() - t0) / 1e9));
        }
    }
    static void kafkaLog() throws Exception {
        var base = Map.<String, Object>of("bootstrap.servers", kafka());
        try (var admin = Admin.create(base)) { admin.createTopics(List.of(new NewTopic("ch28-wait", 1, (short) 1))).all().get(); }
        long[] seen = new long[N]; boolean[] on = {true}; var ready = new CountDownLatch(1);
        var t = Thread.ofPlatform().start(() -> {
            try (var c = new KafkaConsumer<>(Map.<String, Object>of("bootstrap.servers", kafka(), "group.id", "ch28-wait", "auto.offset.reset", "earliest"), new StringDeserializer(), new StringDeserializer())) {
                c.subscribe(List.of("ch28-wait")); while (on[0]) { for (var r : c.poll(Duration.ofMillis(100))) seen[Integer.parseInt(r.value())] = System.nanoTime(); if (!c.assignment().isEmpty()) ready.countDown(); } } });
        try (var p = new KafkaProducer<>(base, new StringSerializer(), new StringSerializer())) { p.partitionsFor("ch28-wait"); ready.await(); Thread.sleep(300); measure("Kafka", seen, n -> p.send(new ProducerRecord<>("ch28-wait", "" + n)).get(), "브로커가 받을 때까지 포함"); }
        on[0] = false; t.join();
    }
    public static void main(String[] a) throws Exception { poll(300); poll(20); kafkaLog(); System.exit(0); }
}
