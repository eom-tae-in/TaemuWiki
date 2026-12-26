package ch59;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;

/** 탈퇴하면 무엇이 남나. 회원 한 줄 말고도 회원을 가리키는 것이 많아요. */
public class Leave {
    Connection db; final Map<String, String> cache = new TreeMap<>(), noticeCopy = new TreeMap<>(); final List<String> calls = new ArrayList<>(); boolean providerDown; int next = 9;

    Leave(String name) {
        db = h2(name); sql(db, "DROP ALL OBJECTS",
            "CREATE TABLE member (id VARCHAR(8) PRIMARY KEY, phone VARCHAR(16), state VARCHAR(8) DEFAULT 'ACTIVE')",
            "CREATE TABLE social_link (provider VARCHAR(8), sub VARCHAR(16), member VARCHAR(8), PRIMARY KEY (provider, sub))",
            "CREATE TABLE login_session (id VARCHAR(8) PRIMARY KEY, member VARCHAR(8))", "CREATE TABLE refresh_family (id VARCHAR(8) PRIMARY KEY, member VARCHAR(8))", "CREATE TABLE push_device (device VARCHAR(8) PRIMARY KEY, member VARCHAR(8))",
            "CREATE TABLE rental (id VARCHAR(8) PRIMARY KEY, rider VARCHAR(8), returned BOOLEAN, fee INT)", "CREATE TABLE ledger (rental VARCHAR(8), member VARCHAR(8), amount INT)",
            // #region todo
            "CREATE TABLE leave_task (member VARCHAR(8), step VARCHAR(16), "
                    + "done BOOLEAN DEFAULT FALSE, tries INT DEFAULT 0, "
                    + "PRIMARY KEY (member, step))",
            // 백업 밖에 따로 둬요. 전화번호 같은 것은 넣지 않아요.
            "CREATE TABLE erased (member VARCHAR(8) PRIMARY KEY)");
            // #endregion
        for (String m : new String[]{"u1", "u2"}) { String p = m.equals("u1") ? "0100001111" : "0100002222";
            write(db, "INSERT INTO member (id, phone) VALUES (?, ?)", m, p); write(db, "INSERT INTO social_link VALUES ('kakao', ?, ?)", "sub-" + m, m); write(db, "INSERT INTO login_session VALUES (?, ?)", "s-" + m, m); write(db, "INSERT INTO refresh_family VALUES (?, ?)", "f-" + m, m); write(db, "INSERT INTO push_device VALUES (?, ?)", "d-" + m, m);
            write(db, "INSERT INTO rental VALUES (?, ?, TRUE, 1000)", "R-" + m, m); write(db, "INSERT INTO ledger VALUES (?, ?, 1000)", "R-" + m, m); cache.put(m, p); noticeCopy.put(m, p); }
    }

    // #region row
    /** 회원 줄만 지워요. */
    void rowOnly(String who) {
        write(db, "DELETE FROM member WHERE id = ?", who);
    }
    // #endregion

    // #region ask
    static final List<String> STEPS = List.of("제공자 연결", "세션과 토큰",
            "푸시 기기", "캐시", "다른 서비스", "회원 정보");

    /** 탈퇴를 받아들여요. 이 순간부터 못 들어오고, 할 일은 표에 남아요. */
    String ask(String who) {
        if (!rows(db, "SELECT id FROM rental WHERE rider = ? "
                + "AND returned = FALSE", who).isEmpty())
            return "먼저 반납해 주세요";
        if (write(db, "UPDATE member SET state = 'LEAVING' "
                + "WHERE id = ? AND state = 'ACTIVE'", who) == 0)
            return "이미 접수됨";
        for (String step : STEPS)
            write(db, "INSERT INTO leave_task (member, step) "
                    + "VALUES (?, ?)", who, step);
        return "접수";                       // 둘은 한 트랜잭션으로 묶어요
    }
    // #endregion
    // #region work
    /** 남은 일을 하나씩. 실패한 일은 표에 남아서 다음에 또 해요. */
    void work(String who) {
        for (String step : rows(db, "SELECT step FROM leave_task "
                + "WHERE member = ? AND done = FALSE", who)) {
            write(db, "UPDATE leave_task SET tries = tries + 1 "
                    + "WHERE member = ? AND step = ?", who, step);
            try { doStep(who, step); } catch (IllegalStateException e) { continue; }
            write(db, "UPDATE leave_task SET done = TRUE "
                    + "WHERE member = ? AND step = ?", who, step);
        }
        if (rows(db, "SELECT step FROM leave_task WHERE member = ? "
                + "AND done = FALSE", who).isEmpty())
            write(db, "UPDATE member SET state = 'LEFT' WHERE id = ?", who);
    }
    // #endregion
    // #region step
    /** 두 번 해도 결과가 같은 일만 있어요. */
    void doStep(String who, String step) {
        switch (step) {
            case "제공자 연결" -> {
                unlinkAtProvider(who);          // 바깥을 부름. 실패할 수 있음
                write(db, "DELETE FROM social_link WHERE member = ?", who);
            }
            case "세션과 토큰" -> {
                write(db, "DELETE FROM login_session WHERE member = ?", who);
                write(db, "DELETE FROM refresh_family WHERE member = ?", who);
            }
            case "푸시 기기" ->
                write(db, "DELETE FROM push_device WHERE member = ?", who);
            case "캐시" -> cache.remove(who);
            case "다른 서비스" -> noticeCopy.remove(who);
            case "회원 정보" -> {               // 줄은 남기고 칸을 비움
                write(db, "UPDATE member SET phone = NULL WHERE id = ?", who);
                write(db, "MERGE INTO erased KEY (member) VALUES (?)", who);
            }
        }
    }
    // #endregion
    void unlinkAtProvider(String who) { if (rows(db, "SELECT sub FROM social_link WHERE member = ?", who).isEmpty()) return; if (providerDown) throw new IllegalStateException("제공자가 답하지 않음"); calls.add("unlink"); }

    // ---- 떠난 사람이 다시 두드리는 문들 ----
    String login(String sub) {
        var m = rows(db, "SELECT member FROM social_link WHERE provider = 'kakao' AND sub = ?", sub); if (!m.isEmpty()) return rows(db, "SELECT id FROM member WHERE id = ? AND state = 'ACTIVE'", m.get(0)).isEmpty() ? "없는 " + m.get(0) + "로 들어감" : m.get(0) + "로 들어감";
        String id = "u" + next++; write(db, "INSERT INTO member (id, phone) VALUES (?, '0100001111')", id); write(db, "INSERT INTO social_link VALUES ('kakao', ?, ?)", sub, id); return "새 회원 " + id;
    }
    int session(String id) { return rows(db, "SELECT member FROM login_session WHERE id = ?", id).isEmpty() ? 401 : 200; }
    int refresh(String id) { return rows(db, "SELECT member FROM refresh_family WHERE id = ?", id).isEmpty() ? 400 : 200; }
    int push(String who) { return rows(db, "SELECT device FROM push_device WHERE member = ?", who).size(); }
    String phones(String who) { var in = new ArrayList<String>(); if (!rows(db, "SELECT phone FROM member WHERE id = ? AND phone IS NOT NULL", who).isEmpty()) in.add("회원 표"); if (cache.containsKey(who)) in.add("캐시"); if (noticeCopy.containsKey(who)) in.add("알림 서비스"); return in.isEmpty() ? "없음" : String.join(", ", in); }
    String sum() { return rows(db, "SELECT SUM(amount) FROM ledger").get(0) + "원"; }
    String mine(String who) { return rows(db, "SELECT id FROM rental WHERE rider = ?", who).size() + "건"; }

    public static void main(String[] args) {
        var bad = new Leave("ch59bad"); var good = new Leave("ch59good"); bad.rowOnly("u1"); good.ask("u1"); good.work("u1");
        int[] w = {36, 22, 22}; row(w, "u1이 탈퇴한 뒤", "회원 줄만 지움", "탈퇴 절차");
        row(w, "로그인해 둔 브라우저로 요청", bad.session("s-u1"), good.session("s-u1")); row(w, "앱의 갱신 토큰", bad.refresh("f-u1"), good.refresh("f-u1")); row(w, "옛 휴대폰으로 가는 알림", bad.push("u1") + "대", good.push("u1") + "대");
        row(w, "전화번호가 남은 곳", bad.phones("u1"), good.phones("u1")); row(w, "제공자에게 연결을 끊으라고 부름", bad.calls.size() + "번", good.calls.size() + "번"); row(w, "카카오로 다시 로그인", bad.login("sub-u1"), good.login("sub-u1"));
        row(w, "새 회원에게 옛 대여가 보이나", "-", good.mine("u9")); row(w, "이번 달 매출 합계", bad.sum(), good.sum());

        var half = new Leave("ch59half"); half.providerDown = true; say(""); int[] h = {30, 12, 12, 26}; row(h, "제공자가 잠깐 답하지 않을 때", "상태", "세션", "남은 일");
        half.ask("u1"); half.line(h, "접수한 바로 뒤"); half.work("u1"); half.line(h, "첫 번째 실행"); half.providerDown = false; half.work("u1"); half.line(h, "두 번째 실행"); say("실행한 횟수: %s", String.join(", ", rows(half.db, "SELECT step || ' ' || tries FROM leave_task WHERE step IN ('제공자 연결', '캐시') ORDER BY step")));

        var old = new Leave("ch59old"); var backup = new ArrayList<>(rows(old.db, "SELECT id || ',' || phone FROM member ORDER BY id")); old.ask("u1"); old.work("u1"); var kept = rows(old.db, "SELECT member FROM erased");
        say(""); int[] r = {36, 16, 16}; row(r, "어제 백업으로 되돌림", "u1의 번호", "u2의 번호"); row(r, "되돌리기 전", old.phone("u1"), old.phone("u2"));
        // #region restore
        write(old.db, "DELETE FROM member");
        for (String line : backup) {
            String[] c = line.split(",");
            write(old.db, "INSERT INTO member (id, phone) VALUES (?, ?)",
                    c[0], c[1]);
        }
        // #endregion
        row(r, "백업을 부은 바로 뒤", old.phone("u1"), old.phone("u2"));
        // #region again
        for (String who : kept)                 // 따로 둔 목록으로 다시 지움
            write(old.db, "UPDATE member SET phone = NULL, state = 'LEFT' "
                    + "WHERE id = ?", who);
        // #endregion
        row(r, "지운 목록을 다시 적용", old.phone("u1"), old.phone("u2"));

        var riding = new Leave("ch59ride"); write(riding.db, "INSERT INTO rental VALUES ('R9', 'u1', FALSE, 0)"); say(""); say("자전거를 타는 중에 탈퇴: %s", riding.ask("u1")); write(riding.db, "UPDATE rental SET returned = TRUE WHERE id = 'R9'"); say("반납한 뒤: %s, 한 번 더 누름: %s", riding.ask("u1"), riding.ask("u1"));

        say(""); int[] m = {36, 18, 18}; row(m, "카카오 연결을 u1에서 u2로 옮긴 뒤", "연결만 옮김", "옮기는 절차"); var a = new Leave("ch59moveA"); var b = new Leave("ch59moveB"); a.linkOnly("u1", "u2"); b.move("u1", "u2");
        row(m, "카카오로 로그인", a.login("sub-u1"), b.login("sub-u1")); row(m, "u1로 열려 있던 브라우저", a.session("s-u1"), b.session("s-u1")); row(m, "u1의 갱신 토큰", a.refresh("f-u1"), b.refresh("f-u1")); row(m, "u1로 가던 알림을 받는 기기", a.push("u1") + "대", b.push("u1") + "대"); row(m, "u2에게 보이는 지난 대여", a.mine("u2"), b.mine("u2"));
        row(m, "돈 기록에 적힌 회원", String.join(" ", rows(a.db, "SELECT member FROM ledger ORDER BY rental")), String.join(" ", rows(b.db, "SELECT member FROM ledger ORDER BY rental")));
    }
    void line(int[] h, String when) { var left = rows(db, "SELECT step FROM leave_task WHERE member = 'u1' AND done = FALSE"); kit.Kit.row(h, when, rows(db, "SELECT state FROM member WHERE id = 'u1'").get(0), door("s-u1"), left.isEmpty() ? "없음" : left.size() > 2 ? left.size() + "가지" : String.join(", ", left)); }
    String phone(String who) { var p = rows(db, "SELECT phone FROM member WHERE id = ? AND phone IS NOT NULL", who); return p.isEmpty() ? "없음" : "…" + p.get(0).substring(6); }
    // #region door
    /** 세션이 있어도 회원 상태를 함께 봐요. */
    int door(String session) {
        return rows(db, "SELECT m.id FROM login_session s JOIN member m "
                + "ON m.id = s.member WHERE s.id = ? "
                + "AND m.state = 'ACTIVE'", session).isEmpty() ? 401 : 200;
    }
    // #endregion
    void linkOnly(String from, String to) { write(db, "UPDATE social_link SET member = ? WHERE member = ?", to, from); }
    // #region move
    /** 두 계정의 주인이 같다는 것을 양쪽 로그인으로 확인한 다음이에요. */
    void move(String from, String to) {
        write(db, "UPDATE social_link SET member = ? WHERE member = ?",
                to, from);
        write(db, "UPDATE rental SET rider = ? WHERE rider = ?", to, from);
        doStep(from, "세션과 토큰");
        doStep(from, "푸시 기기");
        doStep(from, "캐시");
        write(db, "UPDATE member SET state = 'MOVED' WHERE id = ?", from);
        // ledger는 그대로: 그때 누가 냈는지는 바뀌지 않아요
    }
    // #endregion
}
