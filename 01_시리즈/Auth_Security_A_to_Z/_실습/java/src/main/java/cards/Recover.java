package cards;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kit.Kit.*;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.HexFormat;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

/** K04: 인증 기기를 바꾸고, 잃어버렸을 때 되찾아요. 시계는 시간(hour)으로 세는 숫자예요. */
public class Recover {
    static final int WAIT = 24;                       // 이 책이 고른 기다리는 시간

    // #region swap
    /** 기기가 손에 있을 때: 방금 다시 확인한 사람만 새 기기로 바꿔요. */
    static String swap(Connection db, String who, String fresh,
                       boolean justProved) {
        if (!justProved) return "거절: 지금 쓰는 기기로 다시 확인하세요";
        write(db, "INSERT INTO factor VALUES (?, ?, 'ON')", who, fresh);
        write(db, "UPDATE factor SET state = 'OFF' "
                + "WHERE member = ? AND name <> ?", who, fresh);
        tell(db, who, "인증 기기가 바뀜");
        return "바뀜";
    }
    // #endregion

    // #region ask
    /** 기기를 잃었을 때: 복구 코드 하나를 쓰고, 기다리는 신청을 만들어요. */
    static String ask(Connection db, String who, String code, int now) {
        int won = write(db, "UPDATE code SET used = TRUE "
                + "WHERE member = ? AND hash = ? AND used = FALSE",
                who, hash(code));
        if (won != 1) return "거절: 쓸 수 없는 복구 코드";
        write(db, "UPDATE recovery SET state = 'CANCELLED' "
                + "WHERE member = ? AND state = 'WAITING'", who);
        write(db, "INSERT INTO recovery (member, ready, state) "
                + "VALUES (?, ?, 'WAITING')", who, now + WAIT);
        tell(db, who, "복구 신청이 들어옴");       // 본인이 아니면 취소할 틈이에요
        return WAIT + "시간 뒤에 끝낼 수 있음";
    }
    // #endregion

    // #region finish
    /** 기다린 신청을 끝낸 것으로 바꾸는 데 성공한 한 번만 기기를 바꿔요. */
    static String finish(Connection db, String who, String fresh, int now) {
        int won = write(db, "UPDATE recovery SET state = 'DONE' "
                + "WHERE member = ? AND state = 'WAITING' AND ready <= ?",
                who, now);
        if (won != 1) return "거절";
        write(db, "UPDATE factor SET state = 'OFF' WHERE member = ?", who);
        write(db, "INSERT INTO factor VALUES (?, ?, 'ON')", who, fresh);
        write(db, "DELETE FROM session WHERE member = ?", who);
        write(db, "DELETE FROM refresh WHERE member = ?", who);
        tell(db, who, "복구가 끝남");
        return "끝남";
    }
    // #endregion
    static String cancel(Connection db, String who) { return write(db, "UPDATE recovery SET state='CANCELLED' WHERE member=? AND state='WAITING'", who) == 1 ? "취소됨" : "없음"; }
    static void tell(Connection db, String who, String text) { write(db, "INSERT INTO notice VALUES (?,?)", who, text); }
    static String hash(String s) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(UTF_8))); } catch (Exception e) { throw new IllegalStateException(e); } }
    static String code() { byte[] b = new byte[10]; new SecureRandom().nextBytes(b); return HexFormat.of().formatHex(b); }     // 80비트

    static Connection fresh(String name, String... codes) {
        var db = h2(name);
        sql(db, "CREATE TABLE factor (member VARCHAR(8), name VARCHAR(20), state VARCHAR(4))", "INSERT INTO factor VALUES ('u1','옛 폰','ON')", "CREATE TABLE code (member VARCHAR(8), hash CHAR(64), used BOOLEAN)",
                "CREATE TABLE recovery (id INT AUTO_INCREMENT PRIMARY KEY, member VARCHAR(8), ready INT, state VARCHAR(10))", "CREATE TABLE session (member VARCHAR(8))", "INSERT INTO session VALUES ('u1'),('u1')", "CREATE TABLE refresh (member VARCHAR(8))", "INSERT INTO refresh VALUES ('u1')", "CREATE TABLE notice (member VARCHAR(8), text VARCHAR(40))");
        for (String c : codes) write(db, "INSERT INTO code VALUES ('u1',?,FALSE)", hash(c)); return db;
    }
    static String on(Connection db) { return String.join(", ", rows(db, "SELECT name FROM factor WHERE member='u1' AND state='ON'")); }

    public static void main(String[] args) throws Exception {
        int[] w = {38, 40, 14}; row(w, "한 일", "결과", "지금 되는 기기");
        var a = fresh("a"); row(w, "로그인만 된 채로 기기 바꾸기", swap(a, "u1", "새 폰", false), on(a)); row(w, "옛 폰으로 다시 확인하고 바꾸기", swap(a, "u1", "새 폰", true), on(a));
        say("");
        String c1 = code(), c2 = code(); var b = fresh("b", c1, c2);
        row(w, "폰을 잃음: 복구 코드로 신청", ask(b, "u1", c1, 0), on(b)); row(w, "1시간 뒤에 끝내기", finish(b, "u1", "새 폰", 1), on(b));
        var pool = Executors.newFixedThreadPool(2); var go = new CountDownLatch(1); var one = pool.submit(() -> { go.await(); return finish(h2("b"), "u1", "내 새 폰", 25); }); var two = pool.submit(() -> { go.await(); return finish(h2("b"), "u1", "내 새 폰", 25); }); go.countDown();
        var both = java.util.stream.Stream.of(one.get(), two.get()).sorted().toList(); pool.shutdown();
        row(w, "25시간 뒤 동시에 두 번 끝내기", String.join(" / ", both), on(b)); row(w, "쓴 복구 코드로 다시 신청", ask(b, "u1", c1, 30), on(b));
        say("남은 세션 %s개, 갱신 토큰 %s개, 보낸 알림 %s", one(b, "SELECT COUNT(*) FROM session"), one(b, "SELECT COUNT(*) FROM refresh"), rows(b, "SELECT text FROM notice"));
        say("");
        String c3 = code(); var d = fresh("d", c3); row(w, "훔친 복구 코드로 신청", ask(d, "u1", c3, 0), on(d)); row(w, "알림을 본 u1이 취소", cancel(d, "u1"), on(d)); row(w, "25시간 뒤에 끝내기", finish(d, "u1", "도둑의 폰", 25), on(d));
    }
}
