package ch17;

import static lab.Lab.*;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;

/** 자동 커밋이 무엇을 "끝났다"고 저장하는지 세 가지 코드로 봐요. 따로 켠 프로세스를 진짜로 끝내요. */
public class AutoCommit {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0], args[1], args[2]); return; }
        for (String how : List.of("loop", "close", "handoff")) {
            String topic = topic("auto", 1), group = group("auto");
            try (var p = producer()) { for (int i = 0; i < 10; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
            var child = spawn(AutoCommit.class, how, topic, group);
            var done = new String(child.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> l.startsWith("E")).toList();
            var again = new ArrayList<String>();
            try (var c = consumer(group)) { c.assign(List.of(new TopicPartition(topic, 0))); for (var r : during(c, 1500)) again.add(r.value()); }
            var never = new ArrayList<String>(); for (int i = 0; i < 10; i++) if (!done.contains("E" + i) && !again.contains("E" + i)) never.add("E" + i);
            var twice = done.stream().filter(again::contains).toList();
            say("%s%n  저장한 위치 %s, 꺼지기 전에 끝낸 것 %s, 다시 켠 뒤 받은 것 %s", switch (how) { case "loop" -> "poll 반복 안에서 처리하다 죽음"; case "close" -> "처리 중 예외가 나서 닫음"; default -> "다른 스레드에 넘기고 계속 poll하다 죽음"; },
                    saved(group, topic, 0), span(done), span(again));
            say("  두 번 처리 %s, 아무도 처리하지 않음 %s", span(twice), span(never));
        }
    }

    static String span(List<String> l) { return l.isEmpty() ? "없음" : l.size() == 1 ? l.get(0) : l.get(0) + "~" + l.get(l.size() - 1); }

    static void child(String how, String topic, String group) throws Exception {
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        var auto = new Object[] {"enable.auto.commit", "true", "auto.commit.interval.ms", 100, "max.poll.records", 5};
        switch (how) {
            case "loop" -> {
                var c = consumer(group, auto); c.assign(List.of(new TopicPartition(topic, 0)));
                while (true) for (var r : c.poll(Duration.ofMillis(200))) {
                    if (r.offset() == 7) Runtime.getRuntime().halt(1);
                    Thread.sleep(50); out.println(r.value());
                }
            }
            case "close" -> {
                // #region close
                try (var c = consumer(group, auto)) {
                    c.assign(List.of(new TopicPartition(topic, 0)));
                    for (var r : c.poll(Duration.ofSeconds(10))) {      // E0~E4를 받아요
                        if (r.offset() == 2) throw new IllegalStateException("DB 오류");
                        out.println(r.value());
                    }
                }                                                       // 여기서 close()가 불려요
                // #endregion
            }
            case "handoff" -> {
                var c = consumer(group, auto); c.assign(List.of(new TopicPartition(topic, 0)));
                var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
                long until = System.nanoTime() + 1_500_000_000L;
                // #region handoff
                while (System.nanoTime() < until)
                    for (var r : c.poll(Duration.ofMillis(200)))
                        pool.submit(() -> work(r, out));                // 넘기기만 하고 돌아가요
                // #endregion
                Runtime.getRuntime().halt(1);
            }
        }
    }

    static Void work(ConsumerRecord<String, String> r, PrintStream out) throws Exception { Thread.sleep(400); out.println(r.value()); return null; }
}
