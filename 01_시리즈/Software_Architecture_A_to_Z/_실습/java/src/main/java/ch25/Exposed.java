package ch25;

import static ch25.Jpa.tx;
import static kit.Kit.*;

import java.time.Instant;
import java.util.*;
import tools.jackson.databind.json.JsonMapper;

/** 같은 대여 한 건을 엔티티 그대로와 응답용 모양으로 내보내 봐요. */
public class Exposed {
    //#region dto
    /** 밖에 약속한 모양. 표가 바뀌어도 이 이름은 그대로예요. */
    record RentalView(String rentalId, Instant closedAt) {
        static RentalView of(Rental r) { return new RentalView(r.id, r.closedAt); }
    }
    //#endregion

    public static void main(String[] args) {
        var json = JsonMapper.builder().build();
        try (var f = Jpa.open("ch25a", Rental.class, Bike.class)) {
            
            var s = f.getStatistics();
            s.clear(); String a = tx(f, em -> json.writeValueAsString(em.find(Rental.class, "R1"))); show("엔티티, 세션 안에서", s.getPrepareStatementCount(), keys(json, a));
            s.clear(); String b = attempt(() -> { var r = tx(f, em -> em.find(Rental.class, "R1")); return json.writeValueAsString(r); }); show("엔티티, 세션이 닫힌 뒤", s.getPrepareStatementCount(), b.contains("LazyInitialization") ? "오류 LazyInitializationException" : b.replace(" [", "\n    ["));
            s.clear(); String c = tx(f, em -> json.writeValueAsString(RentalView.of(em.find(Rental.class, "R1")))); show("응답용 모양", s.getPrepareStatementCount(), keys(json, c));
        }
    }
    static void show(String what, long sql, String keys) { say("[%s] SQL %d번", what, sql); say("  %s", keys); }
    static String keys(JsonMapper m, String json) { var out = new ArrayList<String>(); String in = ""; for (var e : m.readTree(json).properties()) { if (!e.getValue().isObject()) out.add(e.getKey()); else in = "\n  " + e.getKey() + " 안에 " + String.join(", ", e.getValue().propertyNames()); } return String.join(", ", out) + in; }
}
