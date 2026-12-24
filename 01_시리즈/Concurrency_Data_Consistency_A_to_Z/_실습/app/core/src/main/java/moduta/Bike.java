package moduta;

import jakarta.persistence.*;
import java.io.Serializable;

/** 자전거의 지금 상태. 번호(version_no)는 JPA가 관리하니 코드에서 올리지 않아요. */
// #region entity
@Entity @Table(name = "bike") @IdClass(Bike.Id.class)
public class Bike {
    public record Id(String tenantId, String bikeId) implements Serializable { }
    public enum State { AVAILABLE, HELD }

    @jakarta.persistence.Id String tenantId;
    @jakarta.persistence.Id String bikeId;
    @Enumerated(EnumType.STRING) @Column(name = "bike_state") State state;
    @Version @Column(name = "version_no") int version;

    protected Bike() { }
    public boolean isAvailableAt(int seen) {
        return state == State.AVAILABLE && version == seen;
    }
    public void hold() { state = State.HELD; }
    public void release() { state = State.AVAILABLE; }
    public int version() { return version; }
    public State state() { return state; }
}
// #endregion
