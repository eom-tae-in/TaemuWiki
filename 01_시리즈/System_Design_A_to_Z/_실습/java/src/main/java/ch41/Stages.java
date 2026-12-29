package ch41;

import static lab.Lab.*;
import java.sql.*;
import java.util.*;

/** 알림 1,000건이 "저장, 접수, 도달, 읽음"을 지나는 동안 수가 어떻게 달라지는지 표로 적어 세요. 발송사와 단말은 흉내이고 확률은 가정이에요. */
public class Stages {
    static final Random random = new Random(41);
    // #region tables
    static final String TABLES = """
        CREATE TABLE notice (             -- 이용자에게 알릴 일 하나
          id bigint PRIMARY KEY, user_id int, kind text, about text,
          read_at timestamptz,
          UNIQUE (kind, about));          -- 같은 반납의 같은 알림은 하나
        CREATE TABLE push (               -- 기기 하나에 보내기 하나
          notice_id bigint, device text, state text NOT NULL,
          PRIMARY KEY (notice_id, device));
        """;
    // #endregion
    record Phone(String token, boolean dead, boolean off) {}
    /** 발송사 흉내: 지워진 토큰은 404, 가끔은 받고도 답을 못 줘요(시간 초과). */
    static class Vendor {
        final Map<String, Integer> shown = new HashMap<>(); final Map<String, Set<Long>> seenIds = new HashMap<>(); int calls = 0;
        String send(Phone p, long id, boolean appChecks) {
            calls++; if (p.dead) return "NOT_REGISTERED";
            if (!p.off) { boolean first = seenIds.computeIfAbsent(p.token, k -> new HashSet<>()).add(id); if (first || !appChecks) shown.merge(p.token + "/" + id, 1, Integer::sum); }
            return random.nextDouble() < 0.03 ? "TIMEOUT" : "ACCEPTED";
        }
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            var phones = new HashMap<Integer, List<Phone>>(); for (int u = 0; u < 1000; u++) { var mine = new ArrayList<Phone>(); int n = u % 10 < 6 ? 1 : u % 10 < 9 ? 2 : 3; for (int d = 0; d < n; d++) mine.add(new Phone("U" + u + "-" + d, random.nextDouble() < .08, random.nextDouble() < .10)); phones.put(u, mine); }
            for (boolean appChecks : new boolean[] {false, true}) {
                script(c, "DROP TABLE IF EXISTS push, notice; " + TABLES); var vendor = new Vendor(); int made = 0, sendable = 0;
                for (int turn = 0; turn < 2; turn++) for (int u = 0; u < 1000; u++) if (turn == 0 || u < 50)          // 이벤트 50건은 두 번 도착해요
                    made += write(c, "INSERT INTO notice VALUES (?, ?, 'RETURNED', ?) ON CONFLICT DO NOTHING", (long) u + turn * 10_000, u, "R" + u);
                for (int u = 0; u < 1000; u++) for (var p : phones.get(u)) { sendable++; write(c, "INSERT INTO push VALUES (?, ?, 'READY')", (long) u, p.token); }
                // #region send
                for (int turn = 1; turn <= 3; turn++)                       // 결과를 모르면 같은 알림 번호로 다시
                    for (int u = 0; u < 1000; u++) for (var phone : phones.get(u)) {
                        String was = one(c, "SELECT state FROM push"
                            + " WHERE notice_id = ? AND device = ?", (long) u, phone.token);
                        if (!was.equals("READY") && !was.equals("TIMEOUT")) continue;
                        String said = vendor.send(phone, u, appChecks);     // 접수, 없는 기기, 모름
                        write(c, "UPDATE push SET state = ? WHERE notice_id = ? AND device = ?",
                            said, (long) u, phone.token);
                    }
                // #endregion
                long reached = vendor.shown.size(), twice = vendor.shown.values().stream().filter(n -> n > 1).count(); var people = new TreeSet<Integer>(); for (var k : vendor.shown.keySet()) people.add(Integer.parseInt(k.substring(1, k.indexOf('-'))));
                for (int u : people) if (random.nextDouble() < .4) write(c, "UPDATE notice SET read_at = now() WHERE id = ?", (long) u);
                if (!appChecks) {
                    say("저장한 알림           %,5d건   (이벤트는 1,050번 도착)", made); say("보낼 기기             %,5d대", sendable);
                    say("발송사가 접수         %,5d대   없는 기기 %d대", (long) one(c, "SELECT count(*) FROM push WHERE state = 'ACCEPTED'"), (long) one(c, "SELECT count(*) FROM push WHERE state = 'NOT_REGISTERED'"));
                    say("화면에 뜬 기기        %,5d대   꺼진 기기는 접수만 됐어요", reached); say("한 대라도 뜬 사람     %,5d명", people.size()); say("읽은 사람             %,5d명", (long) one(c, "SELECT count(*) FROM notice WHERE read_at IS NOT NULL")); say("");
                }
                say("%s두 번 뜬 기기 %d대 (발송사를 %,d번 부름)", pad(appChecks ? "앱이 번호를 기억함" : "앱이 번호를 안 봄", 22), twice, vendor.calls);
            }
        }
    }
}
