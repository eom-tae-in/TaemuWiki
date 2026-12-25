package ch25;

import static ch25.Jpa.tx;
import static kit.Kit.*;

import tools.jackson.databind.json.JsonMapper;

/** 엔티티의 칸 이름을 바꾸기 전과 뒤에, 밖의 소비자가 같은 코드로 읽어 봐요. */
public class RenameField {
    static final JsonMapper JSON = JsonMapper.builder().build();

    //#region consumer
    /** 다른 팀의 앱. closedAt을 읽어 "반납됨"을 보여 줘요. */
    static String consumer(String json) {
        var at = JSON.readTree(json).get("closedAt");
        return at == null ? "이용 중" : "반납됨";
    }
    //#endregion

    public static void main(String[] args) {
        int[] w = {26, 18}; row(w, "소비자 앱에 보이는 말", "엔티티 그대로", "응답용 모양");
        try (var f = Jpa.open("ch25c", Rental.class, RentalV2.class, Bike.class)) {
            tx(f, em -> { var r = em.find(Rental.class, "R1"); r.bike = null; return null; });
            String e1 = tx(f, em -> JSON.writeValueAsString(em.find(Rental.class, "R1"))), d1 = tx(f, em -> JSON.writeValueAsString(Exposed.RentalView.of(em.find(Rental.class, "R1"))));
            row(w, "이름을 바꾸기 전", consumer(e1), consumer(d1));
            String e2 = tx(f, em -> JSON.writeValueAsString(em.find(RentalV2.class, "R1"))), d2 = tx(f, em -> { var r = em.find(RentalV2.class, "R1"); return JSON.writeValueAsString(new Exposed.RentalView(r.id, r.returnedAt)); });
            row(w, "closedAt → returnedAt 뒤", consumer(e2), consumer(d2));
            say(""); say("바꾼 뒤 엔티티의 JSON  %s", e2); say("바꾼 뒤 응답의 JSON    %s", d2);
        }
    }
}
