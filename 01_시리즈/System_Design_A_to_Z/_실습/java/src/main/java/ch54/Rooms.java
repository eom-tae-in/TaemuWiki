package ch54;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 채팅방 하나. 메시지에 번호를 붙이는 세 가지 방법, 다시 보내기, 늦게 돌아온 기기, 안 읽은 수. */
public class Rooms {
    static final String SCHEMA = """
        DROP TABLE IF EXISTS messages, rooms, members, loose;
        CREATE TABLE rooms (id int PRIMARY KEY, last_seq bigint NOT NULL DEFAULT 0);
        CREATE TABLE messages (
          room int NOT NULL, seq bigint NOT NULL, sender int NOT NULL,
          client_key text NOT NULL, body text NOT NULL,
          PRIMARY KEY (room, seq), UNIQUE (room, sender, client_key));
        CREATE TABLE members (room int, person int, read_seq bigint NOT NULL DEFAULT 0, unread int NOT NULL DEFAULT 0, PRIMARY KEY (person, room));
        CREATE INDEX ON members (room);
        CREATE TABLE loose (id bigserial, clock_ms bigint, body text); CREATE INDEX ON loose (id); CREATE INDEX ON loose (clock_ms)""";

    // #region send
    /** 방의 줄을 잠그고 다음 번호를 줘요. 같은 메시지가 또 오면 처음 번호를 돌려줘요 */
    static long send(Connection c, int room, int sender, String key, String body)
            throws SQLException {
        c.setAutoCommit(false);
        one(c, "SELECT id FROM rooms WHERE id = ? FOR UPDATE", room);
        Long seq = one(c, """
            SELECT seq FROM messages
             WHERE room = ? AND sender = ? AND client_key = ?""", room, sender, key);
        if (seq == null) {
            seq = one(c, """
                UPDATE rooms SET last_seq = last_seq + 1
                 WHERE id = ? RETURNING last_seq""", room);
            write(c, "INSERT INTO messages VALUES (?, ?, ?, ?, ?)",
                room, seq, sender, key, body);
        }
        c.commit();
        return seq;
    }
    // #endregion

    interface Send { void go(Connection c, int who, int n) throws Exception; }

    /** 스무 명이 2초 동안 보내고, 한 명이 커서로 이어 받아요. 놓친 수를 세요. */
    static void order(String title, Send send, String next, String count) throws Exception {
        long until = System.nanoTime() + 2_000_000_000L; var sent = new LongAdder(); var got = new HashSet<String>();
        try (var pool = pool(20); var people = Executors.newFixedThreadPool(20); var look = open()) {
            var work = new ArrayList<Future<?>>();
            for (int i = 0; i < 20; i++) { int who = i; work.add(people.submit(() -> {
                try (var c = pool.getConnection()) { for (int n = 0; System.nanoTime() < until; n++) { send.go(c, who, n); sent.increment(); } c.setAutoCommit(true); }
                return null; })); }
            long cursor = -1; boolean last = false;
            while (true) {
                for (var line : rows(look, next, cursor)) { var cell = line.split(" \\| "); cursor = Math.max(cursor, Long.parseLong(cell[0])); got.add(cell[1]); }
                if (last) break;
                last = work.stream().allMatch(Future::isDone); if (!last) Thread.sleep(10);
            }
            for (var w : work) w.get();
            long all = one(look, count);
            say("  %s%s%s%,d통", pad(title, 26), pad("%,d통".formatted(all), 12), pad("%,.0f통/s".formatted(all / 2.0), 14), all - got.size());
        }
    }

    public static void main(String[] args) throws Exception {
        try (var c = open()) {
            script(c, SCHEMA); write(c, "INSERT INTO rooms (id) SELECT generate_series(1, 60)");
            say("[한 방에 스무 명이 2초 동안. 저장이 끝나기까지 0~4ms씩 달라요]");
            say("  %s%s%s%s", pad("번호를 정하는 법", 26), pad("저장", 12), pad("한 방의 속도", 14), "이어 받다가 놓침");
            order("보낸 사람의 시계", (x, who, n) -> {
                x.setAutoCommit(false); long clock = System.currentTimeMillis() + (who - 10) * 100;                // 기기마다 시계가 최대 1초 달라요
                write(x, "INSERT INTO loose (clock_ms, body) VALUES (?, ?)", clock, "c" + who + "-" + n); Thread.sleep(ThreadLocalRandom.current().nextInt(5)); x.commit();
            }, "SELECT clock_ms, body FROM loose WHERE clock_ms > ? ORDER BY clock_ms", "SELECT count(*) FROM loose");
            script(c, "TRUNCATE loose RESTART IDENTITY");
            order("DB의 일련번호", (x, who, n) -> {
                x.setAutoCommit(false); write(x, "INSERT INTO loose (body) VALUES (?)", "s" + who + "-" + n); Thread.sleep(ThreadLocalRandom.current().nextInt(5)); x.commit();
            }, "SELECT id, body FROM loose WHERE id > ? ORDER BY id", "SELECT count(*) FROM loose");
            order("방마다 하나씩 센 번호", (x, who, n) -> { Thread.sleep(ThreadLocalRandom.current().nextInt(5)); send(x, 1, who, "m" + n, "안녕"); },
                "SELECT seq, sender || '-' || client_key FROM messages WHERE room = 1 AND seq > ? ORDER BY seq", "SELECT count(*) FROM messages WHERE room = 1");

            say("\n[지하철에서 돌아온 기기]");
            c.setAutoCommit(false); var numbers = new ArrayList<Long>(); int calls = 0;
            for (int n = 0; n < 30; n++) for (int again = 0; again <= (n % 2); again++) { numbers.add(send(c, 2, 7, "off-" + n, "밀린 말 " + n)); calls++; }
            c.setAutoCommit(true);
            say("  밀린 30통을 %d번 보냄(절반은 답을 못 받아 다시). 저장 %s통, 번호 1~%s, 빈 번호 없음", calls,
                one(c, "SELECT count(*) FROM messages WHERE room = 2"), one(c, "SELECT last_seq FROM rooms WHERE id = 2"));
            check(one(c, "SELECT count(*) FROM messages WHERE room = 2").equals(30L), "겹쳐 저장됐어요");
            write(c, "INSERT INTO members (room, person, read_seq) VALUES (2, 1, 0)");
            // #region read
            String read = """
                UPDATE members SET read_seq = GREATEST(read_seq, ?)
                 WHERE room = ? AND person = ? RETURNING read_seq""";
            // #endregion
            long phone = one(c, read, 25L, 2, 1), late = one(c, read, 12L, 2, 1);
            say("  휴대폰이 25번까지 읽음 -> %d. 늦게 온 태블릿의 \"12번까지\" -> %d. 안 읽은 수 %s", phone, late,
                one(c, "SELECT r.last_seq - m.read_seq FROM members m JOIN rooms r ON r.id = m.room WHERE m.person = 1 AND m.room = 2"));

            say("\n[안 읽은 수. 천 명이 있는 방 50개, 방마다 메시지 2,000통]");
            script(c, """
                TRUNCATE members, messages; UPDATE rooms SET last_seq = 2000;
                INSERT INTO messages SELECT r, s, s % 1000, 'k' || s, 'hi' FROM generate_series(1, 50) r, generate_series(1, 2000) s;
                INSERT INTO members (room, person, read_seq, unread) SELECT r, p, (p * 7 + r * 13) % 2000, 0 FROM generate_series(1, 50) r, generate_series(1, 1000) p""");
            for (var t : List.of("messages", "members")) script(c, "VACUUM ANALYZE " + t);
            say("  %s%s%s", pad("방법", 30), pad("메시지 하나 보내기", 22), "내 방 50개의 목록");
            // #region unread
            String count = """
                SELECT m.room, (SELECT count(*) FROM messages x
                                 WHERE x.room = m.room AND x.seq > m.read_seq)
                  FROM members m WHERE m.person = ?""";
            String minus = """
                SELECT m.room, r.last_seq - m.read_seq
                  FROM members m JOIN rooms r ON r.id = m.room WHERE m.person = ?""";
            // #endregion
            String kept = "SELECT room, unread FROM members WHERE person = ?", plus = "UPDATE members SET unread = unread + 1 WHERE room = ?";
            int[] n = {0};
            double plain = took(c, () -> { send(c, 3, 1, "x" + n[0]++, "hi"); c.setAutoCommit(true); });
            double fan = took(c, () -> { send(c, 4, 1, "x" + n[0]++, "hi"); write(c, plus, 4); c.commit(); c.setAutoCommit(true); });
            say("  %s%s%.2fms", pad("볼 때마다 세기", 30), pad("%.1fms".formatted(plain), 22), took(c, () -> rows(c, count, 1 + n[0]++ % 1000)));
            say("  %s%s%.2fms", pad("사람마다 +1 해 두기", 30), pad("%.1fms (1,001줄)".formatted(fan), 22), took(c, () -> rows(c, kept, 1 + n[0]++ % 1000)));
            say("  %s%s%.2fms", pad("마지막 번호 - 읽은 번호", 30), pad("%.1fms".formatted(plain), 22), took(c, () -> rows(c, minus, 1 + n[0]++ % 1000)));
        }
    }
    interface Step { void go() throws Exception; }
    static double took(Connection c, Step s) throws Exception {
        var all = new ArrayList<Double>(); for (int i = 0; i < 60; i++) { long t = System.nanoTime(); s.go(); if (i >= 10) all.add((System.nanoTime() - t) / 1e6); }
        return percentile(all, 50);
    }
}
