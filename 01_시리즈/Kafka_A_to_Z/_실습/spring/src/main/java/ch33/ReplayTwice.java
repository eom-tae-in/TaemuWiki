package ch33;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

/** E06: 세 가지 까닭으로 격리된 세 건을 끝까지 정리해요. 같은 것을 두 번 다시 넣어도 지급은 한 번이에요. */
public class ReplayTwice {
    static final Set<String> regions = ConcurrentHashMap.newKeySet();
    static volatile Pg pg; static volatile Desk desk; static final List<String> seen = new CopyOnWriteArrayList<>();

    static class NoRule extends RuntimeException { NoRule(String s) { super(s); } }
    static class Unreadable extends RuntimeException { Unreadable(String s) { super(s); } }
    static class Conflict extends RuntimeException { Conflict(String s) { super(s); } }

    @EnableAutoConfiguration
    static class App {
        // #region listener
        /** 원래 토픽과, 우리 그룹만 읽는 다시 넣기 토픽을 함께 들어요. */
        @KafkaListener(topics = {"${topic}", "${topic}-rewards-replay"},
                groupId = "rewards")
        void on(ConsumerRecord<String, String> r) throws Exception {
            String region = r.key().split(":")[0];
            if (!regions.contains(region))
                throw new NoRule(region + " 지역의 규칙이 없어요");
            if (!r.value().matches("E\\d+,\\d+"))
                throw new Unreadable("점수가 숫자가 아니에요");
            String result = Rewards.apply(pg, Rewards.Event.of(r));
            seen.add(result);
            if (result.equals("CONFLICT")) throw new Conflict("같은 사건 ID, 다른 내용");
            if (r.headers().lastHeader(Desk.ORIGIN) != null)     // 다시 넣은 것이면
                pg.run("UPDATE quarantine SET state = 'DONE' WHERE origin = ?",
                        Desk.text(r, Desk.ORIGIN));
        }
        // #endregion
        @KafkaListener(topics = "${topic}-dlt", groupId = "desk")
        void dead(ConsumerRecord<String, String> r) throws Exception { desk.collect(r); }

        @Bean DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> kafka) {
            return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka,
                    (r, e) -> new org.apache.kafka.common.TopicPartition(r.topic().replace("-rewards-replay", "") + "-dlt", 0)), new FixedBackOff(0, 0));
        }
    }

    public static void main(String[] args) throws Exception {
        String topic = topic("returns", 1); exact(topic + "-dlt", 1); exact(topic + "-rewards-replay", 1); regions.add("A");
        try (var db = new Pg("desk", "rewards", "quarantine")) {
            pg = db; desk = new Desk(db);
            try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off").run("--topic=" + topic); var p = producer()) {
                Desk.Send toReplay = (key, body, origin) -> { var r = new ProducerRecord<>(topic + "-rewards-replay", key, body); r.headers().add(Desk.ORIGIN, origin.getBytes()); p.send(r).get(); };

                for (String v : List.of("A:R1|E1,200", "A:R1|E1,900", "C:R7|E7,200", "A:R3|E3,이백", "A:R4|E4,200")) send(p, topic, 0, v.split("\\|")[0], v.split("\\|")[1]);
                settle(3, "OPEN"); book("처음");

                step("까닭을 안 고치고 다시 넣기"); say("  보냄 %d건", desk.replay(List.of(ticket("C:R7")), 10, "민지", toReplay)); settle(3, "OPEN"); book("또 실패");

                step("C 지역의 규칙을 넣고, 먼저 미리 보기"); regions.add("C");
                say("  대상 %s", db.rows("SELECT ticket, record_key, body, '이미 지급된 것', (SELECT count(*) FROM payout p WHERE p.tenant_id || ':' || p.ride_id = q.record_key) FROM quarantine q WHERE reason = 'NoRule' AND state = 'OPEN'"));
                say("  첫 번째 누름: 보냄 %d건", desk.replay(List.of(ticket("C:R7")), 10, "민지", toReplay));
                say("  두 번째 누름: 보냄 %d건", desk.replay(List.of(ticket("C:R7")), 10, "민지", toReplay));
                settle(1, "DONE");
                seen.clear(); toReplay.to("C:R7", "E7,200", db.rows("SELECT origin FROM quarantine WHERE record_key = 'C:R7'").get(0));     // 창구를 거치지 않고 억지로 한 번 더
                await(10, "억지로 넣은 것", () -> !seen.isEmpty()); say("  창구를 안 거치고 억지로 또 넣음: 원장의 답 %s", seen);

                step("R3은 값을 고쳐서, R1은 넣지 않고 닫기");
                desk.replayFixed(ticket("A:R3"), "E3,200", "준호", "민지", toReplay);
                desk.close(ticket("A:R1"), "민지", "보내는 쪽의 오류. 200점이 맞음"); settle(2, "DONE"); book("끝");
                say("이력"); for (String l : db.rows("SELECT ticket || '번 ' || who || ': ' || did FROM quarantine_log ORDER BY seq")) say("  %s", l);
                say("격리 토픽에는 그대로 %d건이 남아 있어요", all(topic + "-dlt").size());
            }
        }
    }

    static void step(String what) { say("%n[%s]", what); }
    static long ticket(String key) throws Exception { return pg.number("SELECT ticket FROM quarantine WHERE record_key = ?", key); }
    static void settle(int n, String state) throws Exception { await(20, state + " " + n, () -> pg.number("SELECT count(*) FROM quarantine WHERE state = ?", state) == n && pg.number("SELECT count(*) FROM quarantine WHERE state = 'SENT'") == 0); Thread.sleep(700); }

    // #region book
    /** 대사: 받은 것 = 지급 + 닫음 + 아직 안 끝난 것 */
    static void book(String when) throws Exception {
        long paid = pg.number("SELECT count(*) FROM payout"),
             closed = count("CLOSED"), open = count("OPEN") + count("SENT");
        show(when, paid, closed, open, paid + closed + open == 5);
    }
    static long count(String state) throws Exception {
        return pg.number("SELECT count(*) FROM quarantine WHERE state = ?", state);
    }
    // #endregion
    static void show(String when, long paid, long closed, long open, boolean ok) throws Exception {
        for (String l : pg.rows("SELECT ticket || '번', record_key, body, reason, state, failed || '번 격리' FROM quarantine ORDER BY ticket")) say("  %s", l);
        say("  대사(%s): 받은 것 5 = 지급 %d + 닫음 %d + 안 끝남 %d → %s", when, paid, closed, open, ok ? "맞음" : "안 맞음");
    }
}
