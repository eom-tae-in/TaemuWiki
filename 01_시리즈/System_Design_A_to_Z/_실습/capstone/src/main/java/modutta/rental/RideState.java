package modutta.rental;

import java.util.*;

/** 대여의 진행. 다음에 갈 수 있는 곳을 여기 한곳에만 적어요. */
public enum RideState {
    // #region states
    HELD("WAIT"), UNKNOWN("WAIT", "CALL_CENTER"), REVIEW("CALL_CENTER"),
    ACTIVE("RETURN_BIKE"), RETURN_PENDING("WAIT"), RETURNED(), CANCELLED();

    private static final Map<RideState, Set<RideState>> NEXT = Map.of(
        HELD, Set.of(ACTIVE, UNKNOWN, CANCELLED),
        UNKNOWN, Set.of(ACTIVE, REVIEW),
        REVIEW, Set.of(ACTIVE, CANCELLED),
        ACTIVE, Set.of(RETURN_PENDING),
        RETURN_PENDING, Set.of(RETURNED),
        RETURNED, Set.of(), CANCELLED, Set.of());
    public boolean canGo(RideState to) { return NEXT.get(this).contains(to); }
    // #endregion

    private final List<String> next;
    RideState(String... next) { this.next = List.of(next); }
    public List<String> next() { return next; }
    public boolean waiting() { return this == HELD || this == UNKNOWN || this == RETURN_PENDING; }
    /** 이 상태로 올 수 있는 상태들. UPDATE의 조건으로 써요. */
    public List<String> from() { return Arrays.stream(values()).filter(s -> s.canGo(this)).map(Enum::name).toList(); }
}
