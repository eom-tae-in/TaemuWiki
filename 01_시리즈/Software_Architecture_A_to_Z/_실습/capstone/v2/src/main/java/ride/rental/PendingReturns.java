package ride.rental;

import java.time.Instant;
import java.util.List;

/** 반납과 함께 저장된 보낼 일. 보내는 방법은 몰라요. */
public interface PendingReturns {
    enum State { WAITING, HELD }
    record Waiting(RentalReturned event, State state, int attempts, Instant queuedAt, String lastError) { }

    List<Waiting> due(Instant now, int limit);
    void acknowledge(String tenant, String eventId);
    void failed(String tenant, String eventId, Instant nextTry, String why);
    /** 다시 보내도 낫지 않는 일. 사람이 볼 때까지 옆에 둬요. */
    void hold(String tenant, String eventId, String why);
    void release(String tenant, String eventId);
    List<Waiting> open(String tenant);
}
