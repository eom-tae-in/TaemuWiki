package ch18;

import static lab.Lab.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 프로세스를 통째로 얼렸다가(SIGSTOP) 녹여요. 깨어난 쪽은 자기가 쫓겨난 줄 모르고 하던 일을 이어 해요. */
public class Frozen {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0], args[1], Path.of(args[2]), args[3]); return; }
        for (String how : List.of("plain", "fence")) {
            String topic = topic("frozen", 1), group = group("frozen");
            try (var ledger = new Ledger(false); var p = producer()) {
                try (var db = ledger.open(); var s = db.createStatement()) { s.execute("CREATE TABLE owner(part INTEGER PRIMARY KEY, generation INTEGER NOT NULL)"); s.execute("INSERT INTO owner VALUES (0, 0)"); }
                send(p, topic, 0, "A:R1", "E1");
                var a = spawn(Frozen.class, topic, group, ledger.file.toString(), "A-" + how);
                var talk = a.inputReader(java.nio.charset.StandardCharsets.UTF_8);
                String got = talk.readLine();                                       // A가 받고, 쓰기 직전이에요
                signal(a, "STOP");
                long t0 = System.nanoTime();
                var b = spawn(Frozen.class, topic, group, ledger.file.toString(), "B-" + how);
                await(40, "B의 지급", () -> !ledger.rows().isEmpty());
                double took = (System.nanoTime() - t0) / 1e9;
                signal(a, "CONT");
                String after = talk.readLine(); a.waitFor(20, TimeUnit.SECONDS); b.waitFor(20, TimeUnit.SECONDS);
                say("%s%n  %s → 얼림 → %.0f초 뒤 B가 이어받아 지급 → 녹임 → %s%n  원장 %s", how.equals("plain") ? "그냥 쓰기" : "세대 번호를 확인하고 쓰기", got, took, after, ledger.rows());
            }
        }
    }

    static void child(String topic, String group, Path file, String name) throws Exception {
        try (var c = consumer(group, "session.timeout.ms", 6000, "heartbeat.interval.ms", 1000); var ledger = new Ledger(file)) {
            c.subscribe(List.of(topic));
            ConsumerRecord<String, String> r = take(c, 1).get(0);
            int generation = c.groupMetadata().generationId();
            if (name.startsWith("A")) { say("A가 받음"); Thread.sleep(1000); }
            boolean ok = name.endsWith("plain") ? ledger.pay(r.key(), name.substring(0, 1)) : fenced(ledger, r.key(), name.substring(0, 1), generation);
            if (name.startsWith("A")) say("A가 %s", ok ? "또 지급함" : "쓰려다 막힘");
            try { c.commitSync(); } catch (CommitFailedException late) { }
        }
    }

    static boolean fenced(Ledger ledger, String ride, String who, int generation) throws Exception {
        try (var db = ledger.open()) {
            db.setAutoCommit(false);
            // #region fence
            var mine = db.prepareStatement(
                    "UPDATE owner SET generation = ? WHERE part = 0 AND generation <= ?");
            mine.setInt(1, generation); mine.setInt(2, generation);
            if (mine.executeUpdate() == 0) { db.rollback(); return false; }   // 더 새 주인이 다녀갔어요
            // #endregion
            var pay = db.prepareStatement("INSERT INTO payout VALUES (?, 200, ?)");
            pay.setString(1, ride); pay.setString(2, who); pay.executeUpdate(); db.commit(); return true;
        }
    }
}
