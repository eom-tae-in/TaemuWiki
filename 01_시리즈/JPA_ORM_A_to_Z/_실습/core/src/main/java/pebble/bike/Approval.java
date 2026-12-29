package pebble.bike;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 자전거를 확보했다는 성공 기록이에요. 잠금장치가 열렸거나 결제됐다는 뜻은 아니에요. */
@Entity
@Table(name = "approval")
public class Approval {

    public static final String APPROVE = "APPROVE";

    @EmbeddedId
    private ApprovalId id;

    @Column(name = "rider_id", length = 24, nullable = false)
    private String riderId;

    @Column(name = "operation_name", length = 16, nullable = false)
    private String operationName;

    @Column(name = "idem_key", length = 64, nullable = false)
    private String idemKey;

    @Column(name = "bike_id", length = 24, nullable = false)
    private String bikeId;

    @Column(name = "held_version", nullable = false)
    private int heldVersion;

    protected Approval() {}

    public Approval(ApprovalId id, String riderId, String idemKey, String bikeId, int heldVersion) {
        this.id = id;
        this.riderId = riderId;
        this.operationName = APPROVE;
        this.idemKey = idemKey;
        this.bikeId = bikeId;
        this.heldVersion = heldVersion;
    }

    public ApprovalId getId() { return id; }
    public String getRiderId() { return riderId; }
    public String getIdemKey() { return idemKey; }
    public String getBikeId() { return bikeId; }
    public int getHeldVersion() { return heldVersion; }
}
