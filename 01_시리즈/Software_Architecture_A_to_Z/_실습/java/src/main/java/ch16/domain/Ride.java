package ch16.domain;

/** 요금 규칙을 스스로 아는 대여. */
//#region model
public final class Ride {
    public enum Pass {
        NONE(30), YEAR(60);
        final int freeMinutes;
        Pass(int freeMinutes) { this.freeMinutes = freeMinutes; }
    }

    private final Pass pass;
    private Integer fee;                                       // 끝나야 생겨요

    public Ride(Pass pass) { this.pass = pass; }

    public int feeFor(int minutes) {
        int over = Math.max(0, minutes - pass.freeMinutes);
        return (over + 9) / 10 * 100;
    }

    public void close(int minutes) {
        if (fee != null) throw new IllegalStateException("이미 정한 요금");
        fee = feeFor(minutes);
    }
//#endregion
    public int fee() { return fee; }
}
