package bike.approval;

import jakarta.persistence.*;
import org.springframework.data.domain.Persistable;

/** 승인 이력 한 건. 한 번 적으면 고치지 않아요. */
@Entity
@Table(name = "approval")
public class Approval implements Persistable<ApprovalId> {
    @EmbeddedId private ApprovalId id;
    @Column(name = "rider_id") private String rider;
    @Column(name = "operation_name") private String operation;
    @Column(name = "idem_key") private String key;
    @Column(name = "bike_id") private String bikeNumber;
    @Column(name = "held_version") private int heldVersion;
    @Transient private boolean fresh = true;            // 번호를 우리가 정하니 새것인지 따로 알려줘요

    protected Approval() {}
    public Approval(String number, ApproveCommand c, int heldVersion) {
        this.id = new ApprovalId(c.tenant(), number);
        this.rider = c.rider();
        this.operation = ApproveCommand.OPERATION;
        this.key = c.key();
        this.bikeNumber = c.bikeNumber();
        this.heldVersion = heldVersion;
    }

    @PostLoad @PostPersist void known() { fresh = false; }
    @Override public ApprovalId getId() { return id; }
    @Override public boolean isNew() { return fresh; }

    public String number() { return id.number(); }
    public String rider() { return rider; }
    public String key() { return key; }
    public String bikeNumber() { return bikeNumber; }
    public int heldVersion() { return heldVersion; }
    public BikeId bikeId() { return new BikeId(id.tenant(), bikeNumber); }
}
