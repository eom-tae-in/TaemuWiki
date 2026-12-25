package ch15;

import static kit.Kit.*;

import java.time.Instant;

/** 규칙을 서비스에 두고 엔티티는 칸만 가진 판에, 새 입구가 하나 더 생기면. */
public class Bypass {
    /** 칸과 setter뿐인 대여. */
    static class PlainRental { String status = "ACTIVE"; Instant closedAt; void setStatus(String s) { status = s; } void setClosedAt(Instant t) { closedAt = t; } }

    static class ReturnService {
        void close(PlainRental r, Instant at) {
            if (r.status.equals("RETURNED")) throw new IllegalStateException("이미 반납됨");
            r.setStatus("RETURNED"); r.setClosedAt(at);
        }
    }
    //#region batch
    /** 반년 뒤에 만든 야간 정리. 서비스를 몰랐고, setter가 열려 있었어요. */
    static void nightlyCleanup(PlainRental r) { r.setStatus("RETURNED"); }

    /** 규칙을 가진 대여. 상태를 바꾸는 길이 close 하나예요. */
    static class Rental {
        private Instant closedAt;
        void close(Instant at) {
            if (at == null)
                throw new IllegalArgumentException("언제 끝났는지 필요해요");
            if (closedAt != null && !closedAt.equals(at))
                throw new IllegalStateException("이미 끝난 대여");
            closedAt = at;
        }
        boolean returned() { return closedAt != null; }
    }
    //#endregion
    static int points(Instant at) { return at.isBefore(Instant.parse("2026-03-31T15:00:00Z")) ? 200 : 300; }

    public static void main(String[] args) {
        var plain = new PlainRental(); nightlyCleanup(plain);
        say("setter가 열린 판: 상태 %s, 종료 시각 %s → 점수 계산: %s", plain.status, plain.closedAt, attempt(() -> points(plain.closedAt)).split(":")[1].trim());
        var paid = new PlainRental(); new ReturnService().close(paid, Instant.parse("2026-03-31T14:59:59.999Z")); paid.setClosedAt(Instant.parse("2026-03-31T15:00:00Z"));
        say("                  200점으로 준 대여의 시각을 누가 바꾸면 → 다시 계산하면 %d점", points(paid.closedAt));
        var rental = new Rental(); say("규칙을 가진 판:   종료 시각 없이 닫기 → %s", attempt(() -> { rental.close(null); return "됨"; }).replace("IllegalArgumentException: ", ""));
        rental.close(Instant.parse("2026-03-31T14:59:59.999Z")); say("                  다른 시각으로 또 닫기 → %s", attempt(() -> { rental.close(Instant.parse("2026-03-31T15:00:00Z")); return "됨"; }).replace("IllegalStateException: ", ""));
    }
}
