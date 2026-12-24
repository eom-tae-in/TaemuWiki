package moduta;

import static moduta.Each.*;

/** 버튼을 두 번 눌렀을 때, 누를 때마다 새 키를 만드는 앱과 대여 하나에 키 하나를 쓰는 앱을 비교해요. */
class SameOrNew {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            // #region clicks
            say("누를 때마다 새 키");
            say("  %s", s.post("A", "U1", "click-1", "B17"));
            say("  %s", s.post("A", "U1", "click-2", "B17"));
            s.reset();
            say("대여 하나에 키 하나");
            say("  %s", s.post("A", "U1", "rental-1", "B17"));
            say("  %s", s.post("A", "U1", "rental-1", "B17"));
            // #endregion
            must(s.approvals() == 1, "승인은 한 건이어야 해요");
            s.app.getBean(Returns.class).release("A", "U1", "B17", 8);
            var old = s.post("A", "U1", "rental-1", "B17");
            say("반납한 뒤 같은 키: %s, 그때 번호 %s, 지금 자전거 %s", old, old.body().path("heldVersion"), s.bike("A", "B17"));
            var next = s.post("A", "U1", "rental-2", "B17");
            say("반납한 뒤 새 키: %s, 번호 %s, 지금 자전거 %s", next, next.body().path("heldVersion"), s.bike("A", "B17"));
        });
    }
}
