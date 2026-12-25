package ch12;

import static kit.Kit.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Objects;

/** 무엇이 같으면 같은 것인가요? 값은 담긴 것으로, 엔티티는 번호로 견줘요. */
public class SameOrNot {
    //#region types
    /** 값: 담긴 것이 같으면 같아요. 바꾸지 않고 새로 만들어요. */
    record Points(int amount) {
        Points {
            if (amount < 0) throw new IllegalArgumentException("점수는 0 이상");
        }
        Points plus(Points other) { return new Points(amount + other.amount); }
    }

    /** 식별자도 값이에요. 지역까지 넣어야 한 대여를 가리켜요. */
    record RentalRef(String tenant, String number) { }

    /** 엔티티: 상태가 바뀌어도 번호가 같으면 같은 대여예요. */
    static final class Rental {
        final RentalRef id; Instant closedAt;
        Rental(RentalRef id) { this.id = id; }
        @Override public boolean equals(Object o) {
            return o instanceof Rental r && r.id.equals(id);
        }
        @Override public int hashCode() { return id.hashCode(); }
    }
    //#endregion

    /** 잘못 만든 판: 모든 칸으로 같음을 정했어요. */
    static final class RentalByFields {
        final RentalRef id; Instant closedAt;
        RentalByFields(RentalRef id) { this.id = id; }
        @Override public boolean equals(Object o) { return o instanceof RentalByFields r && r.id.equals(id) && Objects.equals(r.closedAt, closedAt); }
        @Override public int hashCode() { return Objects.hash(id, closedAt); }
    }

    record Fact(String tenant, String eventId, String rental) { }

    public static void main(String[] args) {
        var at = Instant.parse("2026-03-31T14:59:59.999Z"); var r1 = new RentalRef("A", "R1");
        int[] w = {44};
        row(w, "200점과 200점", new Points(200).equals(new Points(200)) ? "같음 (값)" : "다름");
        row(w, "A의 B17과 B의 B17", new RentalRef("A", "B17").equals(new RentalRef("B", "B17")) ? "같음" : "다름 (지역이 달라요)");
        var before = new Rental(r1); var after = new Rental(r1); after.closedAt = at;
        row(w, "타는 중인 R1과 반납한 R1", before.equals(after) ? "같음 (번호가 같아요)" : "다름");
        var e1 = new Fact("A", "E1", "R1"); var e2 = new Fact("A", "E2", "R1");
        row(w, "E1과 E2를 이벤트 번호로", e1.eventId().equals(e2.eventId()) ? "같음" : "다름"); row(w, "E1과 E2를 대여 번호로", e1.rental().equals(e2.rental()) ? "같음 (같은 반납이에요)" : "다름");

        say(""); say("[모든 칸으로 같음을 정하면]");
        var riding = new HashSet<RentalByFields>(); var wrong = new RentalByFields(r1); riding.add(wrong); wrong.closedAt = at;
        say("타는 중 목록에 넣고, 반납한 뒤 찾으면: %s, 지우면: %s, 남은 개수: %d", riding.contains(wrong), riding.remove(wrong), riding.size());
        var good = new HashSet<Rental>(); var right = new Rental(r1); good.add(right); right.closedAt = at;
        say("번호로 정하면                  찾기: %s, 지우기: %s, 남은 개수: %d", good.contains(right), good.remove(right), good.size());

        say(""); say("[같은 반납이 E1, E2로 두 번 왔을 때 지급 열쇠]");
        var byEvent = new HashMap<String, Points>(); var byRental = new HashMap<String, Points>();
        for (var f : new Fact[]{e1, e2}) { byEvent.putIfAbsent(f.tenant() + f.eventId(), new Points(200)); byRental.putIfAbsent(f.tenant() + f.rental() + "RETURN", new Points(200)); }
        say("이벤트 번호가 열쇠: %d점, 대여 번호가 열쇠: %d점", byEvent.values().stream().reduce(new Points(0), Points::plus).amount(), byRental.values().stream().reduce(new Points(0), Points::plus).amount());
    }
}
