package ch04;

import static kit.Kit.*;

import ch04.split.ReturnRule;
import ch04.splinter.Pieces.*;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/** 함께여야 하는 "확인하고 적기"를 두 클래스로 떼었어요. 둘째 흐름이 하나를 빠뜨려요. */
public class Splinters {
    static final Instant AT = Instant.parse("2026-03-31T15:00:00Z");
    static final Map<String, Instant> closed = new HashMap<>();
    static final Map<String, Integer> ledger = new HashMap<>();

    //#region flows
    /** 이용자의 반납. 조각 넷을 차례대로 불러요. */
    static void byRider(String rental) {
        if (new DuplicateChecker().closedAlready(rental, closed)) return;
        new ReturnTimeKeeper().keep(rental, AT, closed);
        new LedgerAdder().add(rental, new PointFinder().find(AT), ledger);
    }

    /** 석 달 뒤에 만든 관리자의 강제 반납. 조각 하나를 안 불렀어요. */
    static void byAdmin(String rental) {
        new ReturnTimeKeeper().keep(rental, AT, closed);
        new LedgerAdder().add(rental, new PointFinder().find(AT), ledger);
    }

    /** 확인과 적기가 한 메서드라 빠뜨릴 수 없어요. */
    static void byAdminTogether(String rental) {
        if (new ReturnRule().accept(rental, "S1", AT, closed))
            new LedgerAdder().add(rental, new PointFinder().find(AT), ledger);
    }
    //#endregion

    public static void main(String[] args) {
        byRider("R1"); byAdmin("R1");
        say("줄마다 나눈 판      반납한 뒤 관리자가 또 닫음 → 원장 %d점", ledger.get("R1"));
        closed.clear(); ledger.clear();
        byRider("R1"); byAdminTogether("R1");
        say("함께 묶은 판        반납한 뒤 관리자가 또 닫음 → 원장 %d점", ledger.get("R1"));
    }
}
