package broken.ch20;

import bike.approval.BikeId;
import jakarta.persistence.*;

/** 결함: 상태 칸을 고칠 수 없다고 잘못 적었어요. */
@Entity @Table(name = "bike")
public class LostBike {
    @EmbeddedId BikeId id;
    // #region wrong
    @Column(name = "bike_state", updatable = false)     // 결함: UPDATE에서 이 칸이 빠져요
    String state;
    // #endregion
    @Column(name = "version_no") int version;

    protected LostBike() {}
    public void hold() { state = "HELD"; }
    public String state() { return state; }
}
