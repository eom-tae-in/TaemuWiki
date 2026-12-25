package ch47;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 답을 못 받은 지급 백 건을 정해 가요. 바깥 포인트 회사는 모의예요. 건수는 지어낸 거예요. */
public class Unsure {
    /** 바깥 회사가 가진 것. 요청 번호 → 준 점수 */
    static final Map<String, Integer> THEIRS = new HashMap<>();
    static String status(String request) { int n = Integer.parseInt(request.substring(1)); if (n > 90) return "답 없음"; return THEIRS.containsKey(request) ? "줌" : "받은 적 없음"; }
    static int twice; static void pay(String request, int points) { if (THEIRS.putIfAbsent(request, points) != null) twice++; }

    static void set(Connection db, String id, String state) { write(db, "UPDATE pay SET state = ? WHERE id = ?", state, id); }
    static List<String> open(Connection db) { return rows(db, "SELECT id FROM pay WHERE state = '모름' ORDER BY id"); }

    //#region ask
    /** 1. 같은 요청 번호로 물어봐요. 없다면 같은 번호로 다시 보내요. */
    static void ask(Connection db) {
        for (String id : open(db)) switch (status(id)) {
            case "줌" -> set(db, id, "줌");
            case "받은 적 없음" -> { pay(id, 200); set(db, id, "줌"); }
            default -> { }                              // 물어도 답이 없어요
        }
    }
    //#endregion
    //#region match
    /** 2. 회사가 밤에 보낸 명세와 견줘요. 번호와 금액이 모두 맞아야 해요. */
    static void match(Connection db, Map<String, Integer> file) {
        for (String id : open(db))
            if (Integer.valueOf(200).equals(file.get(id))) set(db, id, "줌");
    }
    //#endregion

    public static void main(String[] args) {
        var db = h2("unsure"); sql(db, "CREATE TABLE pay(id varchar(9) PRIMARY KEY, state varchar(9))");
        for (int i = 1; i <= 100; i++) { String id = "Q%03d".formatted(i); write(db, "INSERT INTO pay VALUES(?, '모름')", id); if (i <= 70 || i > 90 && i <= 96) THEIRS.put(id, 200); if (i > 96 && i <= 99) THEIRS.put(id, 300); }
        int[] w = {36, 14, 12}; row(w, "한 일", "새로 정함", "남은 모름");
        int before = 100; row(w, "답을 못 받음", "", "100건");
        ask(db); int left = open(db).size(); row(w, "같은 번호로 물어보기", before - left + "건", left + "건"); before = left;
        match(db, Map.copyOf(THEIRS)); left = open(db).size(); row(w, "밤에 명세와 견주기", before - left + "건", left + "건");
        say("\n[사람에게 넘긴 것]"); for (String id : open(db)) say("%s  우리: 200점 부탁  회사: %s", id, THEIRS.containsKey(id) ? THEIRS.get(id) + "점 줌" : "명세에 없음");
        say("\n회사가 준 것 %d건, 이미 준 번호로 다시 부탁한 것 %d건", THEIRS.size(), twice);
    }
}
