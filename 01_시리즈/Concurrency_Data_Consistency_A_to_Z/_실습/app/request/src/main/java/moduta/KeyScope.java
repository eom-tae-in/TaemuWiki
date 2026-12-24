package moduta;

import static moduta.Each.*;

/** 키를 찾을 때 회원과 지역을 빼먹으면 남의 결과가 나와요. */
class KeyScope {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            var mine = s.post("A", "U1", "k1", "B17");
            say("U1이 k1로 B17을 빌림: %s", mine);
            // #region wrong
            var leaked = s.jdbc.sql("SELECT approval_id FROM approval"
                    + " WHERE idem_key = 'k1'")               // 누구의 k1인가요?
                    .query(String.class).optional();
            // #endregion
            say("U2가 k1로 B18을 요청. 키만으로 찾으면 : %s (U1의 승인)", leaked.orElse("없음"));
            must(leaked.orElseThrow().equals(mine.id()), "새어 나와야 해요");
            var other = s.post("A", "U2", "k1", "B18");
            say("U2가 k1로 B18을 요청. 회원까지 넣고 찾으면: %s", other);
            must(other.status() == 201 && !other.id().equals(mine.id()), "다른 명령이에요");
            say("U1이 k1로 B18을 요청: %s", s.post("A", "U1", "k1", "B18"));
        });
    }
}
