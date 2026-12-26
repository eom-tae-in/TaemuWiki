package ch51;

import static kit.Kit.*;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 푸시와 메일. 진짜 푸시 서비스 대신 기기마다 잠금 화면을 흉내 낸 목록을 둬요. */
public class Push {
    static final JdbcTemplate DB = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:push;DB_CLOSE_DELAY=-1"));
    static final TransactionTemplate TX = new TransactionTemplate(new JdbcTransactionManager(DB.getDataSource()));
    static final Map<String, List<String>> SCREENS = new LinkedHashMap<>();       // 기기마다 잠금 화면에 뜬 글

    // #region table
    static final String[] TABLES = {"""
            CREATE TABLE push_device (
              installation VARCHAR(64) PRIMARY KEY,      -- 앱을 설치한 기기 하나
              who          VARCHAR(40) NOT NULL,         -- 지금 로그인한 사람
              login_id     VARCHAR(40) NOT NULL,         -- 어느 로그인에 딸렸는지
              seen_at      TIMESTAMP WITH TIME ZONE NOT NULL)""", """
            CREATE TABLE notice (
              id VARCHAR(40) PRIMARY KEY, who VARCHAR(40) NOT NULL,
              body VARCHAR(200) NOT NULL)"""};
    // #endregion
    // #region bind
    /** 로그인할 때. 이 기기의 주인을 지금 사람으로 바꿔요. */
    static void bind(String installation, String who, String loginId) {
        TX.executeWithoutResult(t -> {
            DB.update("DELETE FROM push_device WHERE installation = ?",
                    installation);
            DB.update("INSERT INTO push_device VALUES (?, ?, ?, CURRENT_TIMESTAMP)",
                    installation, who, loginId);
        });
    }
    /** 로그아웃할 때. 그 로그인에 딸린 기기를 지워요. */
    static void unbind(String loginId) {
        DB.update("DELETE FROM push_device WHERE login_id = ?", loginId);
    }
    /** 내용은 우리 DB에. 밖으로는 번호와 짧은 말만 나가요. */
    static void tell(String who, String body) {
        String id = "N-" + UUID.randomUUID();
        DB.update("INSERT INTO notice VALUES (?, ?, ?)", id, who, body);
        for (String device : DB.queryForList(
                "SELECT installation FROM push_device WHERE who = ?",
                String.class, who))
            push(device, "배송 소식이 있어요", id);
    }
    /** 알림을 눌렀을 때. 번호를 안다고 보여 주지 않아요. */
    static Optional<String> open(String id, String me) {
        return DB.queryForList("SELECT body FROM notice WHERE id = ? AND who = ?",
                String.class, id, me).stream().findFirst();
    }
    // #endregion
    static void push(String device, String shown, String id) { SCREENS.computeIfAbsent(device, d -> new ArrayList<>()).add(shown); lastId = id; }
    static String lastId;

    /** 흔한 첫 판. 등록을 더하기만 하고, 글을 통째로 실어요. */
    static final class First { final List<String[]> rows = new ArrayList<>(); void login(String device, String who) { rows.add(new String[]{device, who}); } void tell(String who, String body) { rows.stream().filter(r -> r[1].equals(who)).forEach(r -> push(r[0], body, "-")); } }

    public static void main(String[] args) {
        for (String t : TABLES) DB.execute(t);
        String body = "문 앞에 뒀어요. 공동현관 0000"; int[] w = {42, 22}; String[][] c = new String[3][2];
        var first = new First(); first.login("tablet", "u1"); first.login("tablet", "u2"); first.tell("u1", body); c[0][0] = seen(); c[1][0] = text(); SCREENS.clear();
        bind("tablet", "u1", "L1"); unbind("L1"); bind("tablet", "u2", "L2"); tell("u1", body); c[0][1] = seen(); SCREENS.clear(); bind("phone", "u1", "L3"); tell("u1", body); c[1][1] = text();
        row(w, "거실 태블릿에서 u1이 나가고 u2가 들어옴", "등록을 더하기만", "주인을 바꾸고 지움"); row(w, "u1의 배송 소식이 태블릿에", c[0][0], c[0][1]); row(w, "잠금 화면에 보이는 글", c[1][0], c[1][1]);
        SCREENS.clear(); bind("tablet", "u1", "L4"); bind("tablet", "u2", "L5"); tell("u1", body); say(""); row(w, "u1이 로그아웃을 안 하고 u2가 들어와도", ""); row(w, "u1의 배송 소식이 태블릿에", "", seen());
        say(""); int[] v = {42, 10}; row(v, "알림이나 메일의 링크를 누른 사람", "내용"); row(v, "받는 사람 u1", open(lastId, "u1").isPresent() ? "보임" : "404"); row(v, "링크를 전달받은 u2", open(lastId, "u2").isPresent() ? "보임" : "404");
    }
    static String seen() { return SCREENS.containsKey("tablet") ? "뜸" : "안 뜸"; }
    static String text() { return SCREENS.values().stream().flatMap(List::stream).findFirst().map(t -> t.contains("공동현관") ? "공동현관 번호까지" : t).orElse("없음"); }
}
