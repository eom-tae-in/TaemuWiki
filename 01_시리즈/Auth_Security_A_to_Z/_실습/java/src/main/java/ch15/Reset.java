package ch15;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kit.Kit.*;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** 비밀번호 재설정 링크 하나를 두 사람이 동시에 쓰면 어떻게 되나요? 시계는 초로 세는 숫자예요. */
public class Reset {
    static final SecureRandom RANDOM = new SecureRandom();

    // #region issue
    /** 메일로 보낼 값은 무작위로 만들고, 표에는 그 해시만 남겨요. */
    static String issue(Connection db, String member, long now) throws Exception {
        byte[] raw = new byte[32]; RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        write(db, "UPDATE reset SET used = TRUE WHERE member = ?", member);
        write(db, "INSERT INTO reset (hash, member, expires, used) "
                + "VALUES (?, ?, ?, FALSE)", hash(token), member, now + 900);
        return token;
    }
    // #endregion
    static String hash(String token) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(UTF_8))); }

    // #region wrong
    /** 먼저 읽어 보고, 괜찮으면 쓴 것으로 적어요. */
    static boolean finishWrong(Connection db, String token, String pw,
                               long now, Runnable between) throws Exception {
        String used = one(db, "SELECT used FROM reset WHERE hash = ? "
                + "AND expires > ?", hash(token), now);
        if (used == null || used.equals("TRUE")) return false;
        between.run();                          // 여기서 다른 요청이 끼어들어요
        write(db, "UPDATE reset SET used = TRUE WHERE hash = ?", hash(token));
        return change(db, token, pw);
    }
    // #endregion

    // #region right
    /** 안 쓴 표를 쓴 것으로 바꾸는 데 성공한 한 사람만 다음으로 가요. */
    static boolean finish(Connection db, String token, String pw, long now)
            throws Exception {
        int won = write(db, "UPDATE reset SET used = TRUE "
                + "WHERE hash = ? AND used = FALSE AND expires > ?",
                hash(token), now);
        return won == 1 && change(db, token, pw);
    }

    /** 비밀번호를 바꾸고, 옛 로그인을 모두 끊고, 알려요. */
    static boolean change(Connection db, String token, String pw)
            throws Exception {
        String who = one(db, "SELECT member FROM reset WHERE hash = ?",
                hash(token));
        write(db, "UPDATE login SET pw = ? WHERE member = ?", pw, who);
        write(db, "DELETE FROM session WHERE member = ?", who);
        write(db, "DELETE FROM refresh WHERE member = ?", who);
        write(db, "INSERT INTO notice VALUES (?, ?)", who, "비밀번호가 바뀜");
        return true;
    }
    // #endregion

    static Connection fresh(String name) {
        var db = h2(name);
        sql(db, "CREATE TABLE login (member VARCHAR(8), pw VARCHAR(20))", "INSERT INTO login VALUES ('u1','옛 비밀번호'),('u2','u2 비밀번호')", "CREATE TABLE reset (hash CHAR(64) PRIMARY KEY, member VARCHAR(8), expires BIGINT, used BOOLEAN)",
                "CREATE TABLE session (id INT, member VARCHAR(8))", "INSERT INTO session VALUES (1,'u1'),(2,'u1'),(3,'u2')", "CREATE TABLE refresh (id INT, member VARCHAR(8))", "INSERT INTO refresh VALUES (1,'u1'),(2,'u2')", "CREATE TABLE notice (member VARCHAR(8), text VARCHAR(40))");
        return db;
    }
    static List<Boolean> twoAtOnce(String db, String token, boolean right) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var meet = new CyclicBarrier(2); var out = new ArrayList<Future<Boolean>>();
            for (String pw : List.of("이용자의 새 값", "공격자의 새 값")) out.add(pool.submit(() -> { var c = h2(db); if (right) { meet.await(); return finish(c, token, pw, 100); } return finishWrong(c, token, pw, 100, () -> { try { meet.await(); } catch (Exception e) { throw new IllegalStateException(e); } }); }));
            var r = new ArrayList<Boolean>(); for (var f : out) r.add(f.get()); return r;
        }
    }
    static String done(List<Boolean> r) { return r.stream().filter(b -> b).count() + "명 성공"; }

    public static void main(String[] args) throws Exception {
        int[] w = {36, 14, 30}; row(w, "한 일", "결과", "");
        fresh("a"); String t1 = issue(h2("a"), "u1", 0); row(w, "읽고 나서 쓰기: 동시에 둘", done(twoAtOnce("a", t1, false)), "알림 " + one(h2("a"), "SELECT COUNT(*) FROM notice") + "건");
        var b = fresh("b"); String t2 = issue(b, "u1", 0); row(w, "조건을 붙여 바꾸기: 동시에 둘", done(twoAtOnce("b", t2, true)), "알림 " + one(b, "SELECT COUNT(*) FROM notice") + "건");
        row(w, "쓴 링크를 다시", finish(b, t2, "x", 101) ? "성공" : "거절", "");
        var c = fresh("c"); String old = issue(c, "u1", 0), now = issue(c, "u1", 10); row(w, "새 링크를 받은 뒤 옛 링크", finish(c, old, "x", 20) ? "성공" : "거절", ""); row(w, "16분 뒤의 새 링크", finish(c, now, "x", 10 + 960) ? "성공" : "거절", "");
        var d = fresh("d"); finish(d, issue(d, "u1", 0), "새 값", 5);
        say(""); say("바꾼 뒤 u1의 세션 %s개, 갱신 토큰 %s개 / u2의 세션 %s개, 갱신 토큰 %s개", one(d, "SELECT COUNT(*) FROM session WHERE member='u1'"), one(d, "SELECT COUNT(*) FROM refresh WHERE member='u1'"), one(d, "SELECT COUNT(*) FROM session WHERE member='u2'"), one(d, "SELECT COUNT(*) FROM refresh WHERE member='u2'"));
        say("표에 메일로 보낸 값이 그대로 있나: %s", rows(b, "SELECT * FROM reset").toString().contains(t2) ? "있음" : "없음(해시만)");
    }
}
