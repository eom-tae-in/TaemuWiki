package ch17.app;

import java.time.Instant;
import java.util.Optional;

//#region port
/** 나가는 포트: 우리가 저장소에 부탁하는 말. SQL도 HTTP도 없어요. */
public interface Rentals {
    record Rental(String tenant, String id, Instant closedAt) { }

    Optional<Rental> find(String tenant, String id);

    /** 아직 안 닫혔을 때만 닫고 true. 동시에 와도 true는 한 번이에요. */
    boolean closeIfOpen(String tenant, String id, Instant at);
}
//#endregion
