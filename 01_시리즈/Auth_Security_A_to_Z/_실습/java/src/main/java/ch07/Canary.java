package ch07;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 가짜 개인정보에 표식을 달고, 가입 한 번에 어디까지 퍼지는지 찾아요. */
public class Canary {
    /** 외부 로그인이 돌려준 값. 모두 지어낸 표식이에요. */
    static final Map<String, String> CAME = new LinkedHashMap<>(Map.of());
    static {
        CAME.put("sub", "SUB-CANARY"); CAME.put("nickname", "NICK-CANARY"); CAME.put("email", "MAIL-CANARY");
        CAME.put("phone", "PHONE-CANARY"); CAME.put("birthday", "BIRTH-CANARY");
    }
    static final class Places { final Connection db; final StringBuilder log = new StringBuilder(), event = new StringBuilder(), cache = new StringBuilder(), backup = new StringBuilder(); Places(String n) { db = h2(n); } }

    // #region wide
    /** 편하게 만든 판: 받은 것을 통째로 넣고, 통째로 알려요. */
    static void joinWide(Places p, Map<String, String> came) {
        sql(p.db, "CREATE TABLE member (id INT, raw VARCHAR)");
        write(p.db, "INSERT INTO member VALUES (1, ?)", came.toString());
        p.log.append("가입 처리 ").append(came);              // 문제 생기면 보려고
        p.event.append("MemberJoined ").append(came);        // 다른 서비스가 쓸지 몰라서
        p.cache.append("member:1 ").append(came);
    }
    // #endregion
    // #region narrow
    /** 쓸 곳이 정해진 것만 고르는 판. */
    static void joinNarrow(Places p, Map<String, String> came) {
        sql(p.db, "CREATE TABLE member (id INT, sub VARCHAR, nickname VARCHAR)");
        write(p.db, "INSERT INTO member VALUES (1, ?, ?)",
                came.get("sub"), came.get("nickname"));
        p.log.append("가입 처리 member=1");
        p.event.append("MemberJoined member=1");             // 받는 쪽이 필요하면 물어요
        p.cache.append("member:1 ").append(came.get("nickname"));
    }
    // #endregion

    public static void main(String[] args) {
        var wide = new Places("wide"); joinWide(wide, CAME); show("통째로 넣은 판", wide);
        say("");
        var narrow = new Places("narrow"); joinNarrow(narrow, CAME); show("고른 판", narrow);
    }
    static void show(String title, Places p) {
        p.backup.append(String.join("\n", rows(p.db, "SCRIPT")));                       // 밤마다 뜨는 백업
        var where = new LinkedHashMap<String, String>();
        where.put("DB", String.join(" ", rows(p.db, "SELECT * FROM member"))); where.put("로그", p.log.toString()); where.put("이벤트", p.event.toString());
        where.put("캐시", p.cache.toString()); where.put("백업", p.backup.toString());
        int[] w = {18, 8, 8, 8, 8, 8, 8};
        say("# " + title); row(w, "받은 값", "DB", "로그", "이벤트", "캐시", "백업", "합");
        int all = 0;
        for (var c : CAME.entrySet()) {
            var cells = new java.util.ArrayList<Object>(List.of(c.getKey())); int n = 0;
            for (String text : where.values()) { boolean hit = text.contains(c.getValue()); cells.add(hit ? "있음" : "-"); if (hit) n++; }
            cells.add(n); all += n; row(w, cells.toArray());
        }
        say("퍼진 자리 %d곳", all);
    }
}
