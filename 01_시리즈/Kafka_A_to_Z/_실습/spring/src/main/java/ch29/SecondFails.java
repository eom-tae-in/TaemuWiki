package ch29;

import static lab.Lab.*;

import java.util.*;
import lab.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.kafka.annotation.KafkaListener;

/** 세 건 중 두 번째에서만 실패해요. 예외를 던질 때와 프로세스가 죽을 때, 저장된 위치와 다시 오는 범위를 재요. */
public class SecondFails {
    static Pg pg; static String topic, group, how;
    static boolean failed;

    // #region listener
    @EnableAutoConfiguration
    static class App {
        @KafkaListener(id = "rewards", topics = "${topic}")
        void onReturn(ConsumerRecord<String, String> r) throws Exception {
            say("  %s 받음 (지금 저장된 위치 %s)", r.key(), saved(group, topic, 0));
            if (r.key().equals("A:R2") && !failed) {
                failed = true;
                if (how.equals("throw"))
                    throw new IllegalStateException("처음 한 번만 실패");
                if (how.equals("die")) Runtime.getRuntime().halt(1);      // 그 자리에서 죽어요
            }
            say("     지급 %s", Rewards.apply(pg, Rewards.Event.of(r)));
        }
    }
    // #endregion

    /** 앱 하나를 켜고, 세 건이 모두 끝나거나 죽을 때까지 기다려요. */
    static void app(String[] a) throws Exception {
        topic = a[1]; group = "rewards"; how = a[3]; pg = Pg.of(a[4]);
        try (var app = new SpringApplicationBuilder(App.class).properties("logging.level.root=off")
                .run("--topic=" + topic, "--spring.kafka.listener.ack-mode=" + a[2], "--spring.kafka.consumer.properties.session.timeout.ms=6000")) {
            await(30, "세 건", () -> Objects.equals(saved(group, topic, 0), 3L));
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { app(args); return; }
        for (String how : List.of("throw", "die")) for (String mode : List.of("record", "batch")) {
            try (var db = new Pg("second", "rewards")) {
                String t = topic("second", 1);
                try (var p = producer()) { for (int i = 1; i <= 3; i++) send(p, t, 0, "A:R" + i, "E" + i + ",200"); }
                try (var admin = admin()) { admin.deleteConsumerGroups(List.of("rewards")).all().get(); } catch (Exception none) { /* 처음이면 없어요 */ }
                say("[%s, ack-mode=%s]", how.equals("throw") ? "두 번째에서 예외" : "두 번째에서 프로세스가 죽음", mode);
                child(t, mode, how, db.schema);
                if (how.equals("die")) { say("  -- 다시 켬 --"); child(t, mode, "ok", db.schema); }
                say("  끝: 저장된 위치 %d, 지급 %d건, 잔액 %d점%n", saved("rewards", t, 0), db.number("SELECT count(*) FROM payout"), db.number("SELECT sum(points) FROM balance"));
            }
        }
    }
    static void child(String... args) throws Exception {
        var all = new ArrayList<>(List.of("app")); all.addAll(List.of(args));
        var p = spawn(SecondFails.class, all.toArray(String[]::new));
        p.getInputStream().transferTo(System.out); p.waitFor();
    }
}
