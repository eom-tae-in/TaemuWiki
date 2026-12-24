package bike.list;

import bike.approval.*;
import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

/** 목록 화면이 읽는 승인. 쓰지 않고 읽기만 해요. */
@Entity(name = "ApprovalRow") @Immutable
@Table(name = "approval")
public class ApprovalRow {
    @EmbeddedId private ApprovalId id;
    @Column(name = "rider_id") private String rider;
    // #region bike
    @ManyToOne(fetch = FetchType.LAZY)                  // 자전거는 쓸 때 읽어요
    @JoinColumn(name = "tenant_id", insertable = false, updatable = false)
    @JoinColumn(name = "bike_id", insertable = false, updatable = false)
    private Bike bike;
    // #endregion

    protected ApprovalRow() {}

    public String number() { return id.number(); }
    public String rider() { return rider; }
    public Bike bike() { return bike; }
}
