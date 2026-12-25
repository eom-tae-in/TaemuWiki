package ride.rental.domain;

import static ride.rental.Refused.Why.*;

import java.time.*;
import ride.rental.DeviceReports.Outcome;
import ride.rental.Refused;
import ride.rental.Rides.State;

/** 대여 한 건. 상태를 바꾸는 규칙은 모두 여기 있어요. */
public record Rental(String tenant, String id, String rider, String bike, String key, String command,
                     State state, Instant startedAt, Instant returnedAt, String station) {
    static final Duration DEVICE_PATIENCE = Duration.ofSeconds(30), CLOCK_SKEW = Duration.ofMinutes(2);

    //#region device
    /** 답이 늦으면 모름이에요. 열렸을 수도 있으니 아무에게도 안 줘요. */
    public boolean overdue(Instant now) {
        return state == State.UNLOCKING
                && startedAt.plus(DEVICE_PATIENCE).isBefore(now);
    }
    public Rental deviceSaid(Outcome outcome) {
        if (state != State.UNLOCKING && state != State.UNKNOWN) return this;
        return with(outcome == Outcome.UNLOCKED ? State.RIDING : State.FAILED);
    }
    //#endregion
    //#region close
    /** 잠근 시각은 증거예요. 처리한 시각으로 바꾸지 않아요. */
    public Rental close(Instant lockedAt, String where, Instant now) {
        if (state == State.RETURNED) {
            if (returnedAt.equals(lockedAt)
                    && (where == null || where.equals(station))) return this;
            throw new Refused(RETURN_CONFLICT, "이미 다른 내용으로 반납됐어요");
        }
        if (state != State.RIDING)
            throw new Refused(NOT_RIDING, "타고 있는 대여가 아니에요");
        if (lockedAt.isBefore(startedAt)
                || lockedAt.isAfter(now.plus(CLOCK_SKEW)))
            throw new Refused(BAD_EVIDENCE, "잠근 시각을 받아들일 수 없어요");
        return new Rental(tenant, id, rider, bike, key, command,
                State.RETURNED, startedAt, lockedAt, where);
    }
    /** 모르던 칸만 채워요. 이미 아는 대여소는 바꾸지 않아요. */
    public Rental foundAt(String where) {
        if (state != State.RETURNED) throw new Refused(NOT_RIDING, "아직 반납되지 않았어요");
        if (where.equals(station)) return this;
        if (station != null) throw new Refused(RETURN_CONFLICT, "이미 " + station + "로 알고 있어요");
        return new Rental(tenant, id, rider, bike, key, command, state, startedAt, returnedAt, where);
    }
    //#endregion
    public Rental with(State next) { return new Rental(tenant, id, rider, bike, key, command, next, startedAt, returnedAt, station); }
}
