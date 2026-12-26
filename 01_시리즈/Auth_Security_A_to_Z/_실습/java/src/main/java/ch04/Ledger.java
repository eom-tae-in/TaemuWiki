package ch04;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kit.Kit.*;

import java.sql.Connection;
import java.util.Base64;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 지급 원장. 누가 몰래 고치거나 지웠을 때 알아차릴 수 있나요? */
public class Ledger {
    static final byte[] KEY = new byte[32];
    static { new java.security.SecureRandom().nextBytes(KEY); }

    // #region chain
    /** 앞줄의 도장까지 넣어 찍어요. 중간을 고치면 그 뒤가 모두 안 맞아요. */
    static String seal(String before, String line) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(KEY, "HmacSHA256"));
        byte[] text = (before + "|" + line).getBytes(UTF_8);
        return HexFormat.of().formatHex(mac.doFinal(text));
    }

    static String check(Connection db, int expected) throws Exception {
        String before = ""; int no = 0;
        for (String row : rows(db, "SELECT * FROM ledger ORDER BY no")) {
            String[] c = row.split(" \\| "); no++;      // 번호, 회원, 점수, 도장
            if (!c[0].equals("" + no)) return no + "번 줄이 없어요";
            String now = seal(before, c[0] + c[1] + c[2]);
            if (!now.equals(c[3])) return no + "번 줄이 안 맞아요";
            before = c[3];
        }
        int lost = expected - no;
        return lost == 0 ? "이상 없음" : "끝의 " + lost + "줄이 없어요";
    }
    // #endregion

    static void add(Connection db, int no, String who, int points) throws Exception {
        String before = no == 1 ? "" : one(db, "SELECT seal FROM ledger WHERE no=?", no - 1);
        write(db, "INSERT INTO ledger VALUES (?,?,?,?)", no, who, points, seal(before, no + who + points));
    }
    static Connection fresh(String name) throws Exception {
        var db = h2(name); sql(db, "CREATE TABLE ledger (no INT PRIMARY KEY, who VARCHAR(8), points INT, seal CHAR(64))");
        int[] p = {200, 300, 300, 200}; for (int i = 0; i < 4; i++) add(db, i + 1, i % 2 == 0 ? "u1" : "u2", p[i]); return db;
    }
    static String sum(Connection db) { return one(db, "SELECT SUM(points) FROM ledger"); }

    public static void main(String[] args) throws Exception {
        int[] w = {38, 10, 22};
        row(w, "원장에 생긴 일", "합계", "도장 검사");
        var a = fresh("a"); row(w, "아무 일 없음", sum(a), check(a, 4));
        var b = fresh("b"); sql(b, "UPDATE ledger SET points = 3000 WHERE no = 2"); row(w, "2번 줄을 300에서 3000으로 고침", sum(b), check(b, 4));
        var c = fresh("c"); sql(c, "DELETE FROM ledger WHERE no = 3"); row(w, "3번 줄을 지움", sum(c), check(c, 4));
        var d = fresh("d"); sql(d, "DELETE FROM ledger WHERE no = 4"); row(w, "마지막 줄을 지움", sum(d), check(d, 4));
        var e = fresh("e"); add(e, 5, "u2", -100); row(w, "틀린 지급을 정정 줄로 바로잡음", sum(e), check(e, 5));
    }
}
