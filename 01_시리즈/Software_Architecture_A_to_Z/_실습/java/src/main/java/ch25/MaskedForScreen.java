package ch25;

import static ch25.Jpa.tx;
import static kit.Kit.*;

/** 화면에만 가려서 보여 주려고 이름을 바꿨더니 DB가 바뀌어요. */
public class MaskedForScreen {
    record Masked(String id, String rider) { }

    public static void main(String[] args) throws Exception {
        try (var f = Jpa.open("ch25b", Rental.class, Bike.class); var db = h2("ch25b")) {
            int[] w = {26, 14, 14}; row(w, "", "화면", "DB의 이름", "UPDATE");
            row(w, "처음", "", one(db, "SELECT riderName FROM rental"), "");
            var s = f.getStatistics(); s.clear();
            String copy = tx(f, em -> { var r = em.find(Rental.class, "R1"); return new Masked(r.id, "김**").rider(); });
            row(w, "응답용 모양에 가려서 담음", copy, one(db, "SELECT riderName FROM rental"), s.getEntityUpdateCount() + "번");
            s.clear();
            //#region dirty
            String shown = tx(f, em -> {
                var r = em.find(Rental.class, "R1");
                r.riderName = "김**";            // 화면에만 쓰려고
                return r.riderName;              // save를 부르지 않았어요
            });
            //#endregion
            row(w, "엔티티를 고쳐서 보냄", shown, one(db, "SELECT riderName FROM rental"), s.getEntityUpdateCount() + "번");
        }
    }
}
