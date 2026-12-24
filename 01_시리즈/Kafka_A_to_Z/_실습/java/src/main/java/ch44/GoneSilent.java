package ch44;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;
import lab.Watch;
import org.apache.kafka.clients.consumer.ConsumerConfig;

/** 앱이 스스로 알리는 "밀린 양"은 앱이 죽으면 함께 사라져요. 화면에 마지막 값 0이 남아 있으면 멀쩡해 보여요. */
public class GoneSilent {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args[0], args[1]); return; }
        String topic = topic("silent", 1), group = group("rewards");
        try (var p = producer(); var watch = new Watch()) {
            for (int i = 1; i <= 50; i++) send(p, topic, 0, "A:R" + i, "E" + i);
            var app = spawn(GoneSilent.class, topic, group); var seen = new AtomicReference<>("아직 없음"); var when = new AtomicLong();
            var ear = new Thread(() -> { try (var in = app.inputReader()) { for (String s; (s = in.readLine()) != null; ) { seen.set(s); when.set(System.nanoTime()); } } catch (Exception closed) { } });
            ear.setDaemon(true); ear.start();
            await(30, "앱이 다 읽기", () -> Objects.equals(saved(group, topic, 0), 50L) && seen.get().equals("0")); Thread.sleep(1500);
            say("%s%s%s", wide("", 26), wide("앱이 마지막으로 알린 값", 32), "밖에서 물은 값");
            show("평소", seen, when, watch, group, topic);
            signal(app, "STOP"); feed(p, topic, 51, 250); Thread.sleep(4000);
            show("앱이 얼어붙음 + 200건", seen, when, watch, group, topic);
            signal(app, "CONT"); signal(app, "KILL"); app.waitFor(); feed(p, topic, 251, 350); Thread.sleep(3000);
            show("앱이 죽음 + 100건", seen, when, watch, group, topic);
        }
    }
    static void feed(org.apache.kafka.clients.producer.KafkaProducer<String, String> p, String topic, int from, int to) throws Exception { for (int i = from; i <= to; i++) send(p, topic, 0, "A:R" + i, "E" + i); }

    static void show(String what, AtomicReference<String> seen, AtomicLong when, Watch watch, String group, String topic) throws Exception {
        say("%s%s밀린 양 %d", wide(what, 26), wide("밀린 양 %s (%.0f초 전)".formatted(seen.get(), (System.nanoTime() - when.get()) / 1e9), 32), watch.look(group, topic).get(0).lag());
    }

    static void app(String topic, String group) throws Exception {
        try (var c = consumer(group)) {
            c.subscribe(List.of(topic));
            // #region own
            var lag = c.metrics().values().stream()
                    .filter(m -> m.metricName().name().equals("records-lag-max")).findFirst().get();
            while (true) {
                c.poll(Duration.ofMillis(200)); c.commitSync();
                if (lag.metricValue() instanceof Double d && !d.isNaN())
                    System.out.printf("%.0f%n", d);           // 앱이 스스로 알려요
            }
            // #endregion
        }
    }
}
