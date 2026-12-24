package moduta;

import static moduta.Each.*;

/** 키를 지운 뒤에 옛 요청이 다시 오면 새 명령이 돼요. */
class ForgottenKey {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            var first = s.post("A", "U1", "k1", "B17");
            s.app.getBean(Returns.class).release("A", "U1", "B17", 8);
            say("빌렸다가 반납: %s, 자전거 %s", first, s.bike("A", "B17"));
            var kept = s.post("A", "U1", "k1", "B17");
            say("키가 남아 있을 때 다시 옴: %s, 자전거 %s", kept.id().equals(first.id()) ? "최초 승인 그대로" : "새 승인", s.bike("A", "B17"));
            // #region forget
            s.jdbc.sql("UPDATE approval SET idem_key = approval_id"
                    + " WHERE idem_key = 'k1'").update();     // 오래된 키를 지웠어요
            // #endregion
            var ghost = s.post("A", "U1", "k1", "B17");
            say("키를 지운 뒤 다시 옴: %s, 자전거 %s", ghost.id().equals(first.id()) ? "최초 승인 그대로" : "새 승인", s.bike("A", "B17"));
            must(s.bike("A", "B17").equals("HELD·10"), "빌린 적 없는 대여가 생겨요");
        });
    }
}
