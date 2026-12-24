package ch43;

import static lab.Lab.*;

import java.nio.file.*;
import java.util.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;

/** 한 묶음(20건, 10초어치)을 처리하는 가운데에 종료 신호(SIGTERM)를 보내요. 끝날 때까지 기다려 주는 시간과, 하던 것만 끝내는 설정을 견줘요. */
public class StopInBatch {
    static Path diary;

    @EnableAutoConfiguration
    static class App {
        final JdbcTemplate jdbc;
        App(JdbcTemplate jdbc) { this.jdbc = jdbc; }

        // #region listener
        @KafkaListener(topics = "${topic}", groupId = "${group}")
        void on(ConsumerRecord<String, String> r) throws Exception {
            note("시작 " + r.value());
            try {
                Thread.sleep(500);                                     // 한 건에 0.5초
                jdbc.update("INSERT INTO paid VALUES (?) "
                    + "ON CONFLICT DO NOTHING", r.value());
            } catch (Exception e) { note("실패 " + why(e)); throw e; }
        }
        // #endregion
    }
    static void note(String line) throws Exception { Files.writeString(diary, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
    static String why(Throwable e) { while (e.getCause() != null && e.getCause() != e) e = e.getCause(); return e.getClass().getSimpleName(); }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args); return; }
        try (var pg = new Pg("stop_batch")) {
            say("%s%s%s%s%s%s", wide("종료 신호를 받으면", 24), wide("끄는 데", 9), wide("끝낸 것", 9), wide("실패", 6), wide("저장한 위치", 13), "다시 켠 뒤 두 번 부른 것");
            for (var way : List.of(
                    // #region ways
                    of("5초까지만 기다림",
                        "--spring.lifecycle.timeout-per-shutdown-phase=5s"),
                    of("다 끝날 때까지 기다림",
                        "--spring.lifecycle.timeout-per-shutdown-phase=30s"),
                    of("하던 한 건만 끝냄",
                        "--spring.kafka.listener.immediate-stop=true"))) {
                    // #endregion
                pg.run("DROP TABLE IF EXISTS paid"); pg.run("CREATE TABLE paid (event_id text PRIMARY KEY)");
                String topic = topic("stop", 1), group = group("stop"); diary = Files.createTempFile("stop", ".txt");
                try (var p = producer()) { for (int i = 1; i <= 20; i++) send(p, topic, 0, "A:R" + i, "E" + i); }
                var child = spawn(StopInBatch.class, diary.toString(), pg.schema, topic, group, way[1]);
                await(60, "세 건", () -> count("시작 ", false) >= 4);
                long t = System.nanoTime(); child.destroy(); child.waitFor(); double took = (System.nanoTime() - t) / 1e9;
                String done = pg.rows("SELECT count(*) FROM paid").get(0); long bad = count("실패 ", false); Object at = saved(group, topic, 0);
                var why = new TreeSet<>(Files.readAllLines(diary).stream().filter(x -> x.startsWith("실패 ")).map(x -> x.substring(3)).toList());
                long called = count("시작 ", false); t = System.nanoTime(); child = spawn(StopInBatch.class, diary.toString(), pg.schema, topic, group, way[1]);
                await(90, "첫 건", () -> at != null && at.equals(20L) || count("시작 ", false) > called); double first = (System.nanoTime() - t) / 1e9;
                await(60, "나머지", () -> Objects.equals(saved(group, topic, 0), 20L)); child.destroy(); child.waitFor();
                say("%s%s%s%s%s%s%s", wide(way[0], 24), wide(String.format("%.1f초", took), 9), wide(done + "건", 9), wide(bad + "번", 6), wide(at == null ? "없음" : at, 13), count("시작 ", true) + "건", why.isEmpty() ? "" : "\n    실패의 이름: " + String.join(", ", why));
                say("    다시 켠 뒤 첫 건까지 %s, 마지막에 표에 있는 것 %s건", at != null && at.equals(20L) ? "(남은 것 없음)" : String.format("%.0f초", first), pg.rows("SELECT count(*) FROM paid").get(0)); Files.delete(diary);
            }
        }
    }
    static String[] of(String... way) { return way; }
    static long count(String head, boolean twice) throws Exception {
        var seen = Files.readAllLines(diary).stream().filter(x -> x.startsWith(head)).toList();
        return twice ? seen.size() - new HashSet<>(seen).size() : seen.size();
    }
    static void app(String[] a) {
        diary = Path.of(a[0]);
        new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run("--spring.datasource.url=" + Pg.URL + "&currentSchema=" + a[1], "--topic=" + a[2], "--group=" + a[3], a[4]);
    }
}
