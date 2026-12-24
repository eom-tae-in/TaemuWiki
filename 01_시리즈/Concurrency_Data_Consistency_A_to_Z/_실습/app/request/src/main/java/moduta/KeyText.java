package moduta;

import static moduta.Each.*;

/** 앱은 k1과 K1을 다른 글자로 보는데, DB는 같다고 볼 수 있어요. */
class KeyText {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            say("DB에게 'k1' = 'K1'을 물으면 %s", s.jdbc.sql("SELECT idem_key = 'K1' FROM (SELECT CAST('k1' AS CHAR(2)) AS idem_key) t").query(Boolean.class).single() ? "같다" : "다르다");
            s.post("A", "U1", "k1", "B17");
            say("k1로 B17을 빌린 뒤, K1로 B18을 요청: %s", s.post("A", "U1", "K1", "B18"));
            if (!s.db.equals("mysql")) return;
            s.reset();
            // #region binary
            s.jdbc.sql("""
                ALTER TABLE approval MODIFY idem_key VARCHAR(64)
                COLLATE utf8mb4_0900_bin NOT NULL
                """).update();
            // #endregion
            s.post("A", "U1", "k1", "B17");
            say("글자 그대로 비교하게 바꾼 뒤: %s", s.post("A", "U1", "K1", "B18"));
        });
    }
}
