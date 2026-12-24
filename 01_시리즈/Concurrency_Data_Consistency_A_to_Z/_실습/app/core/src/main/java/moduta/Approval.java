package moduta;

import jakarta.persistence.*;
import java.io.Serializable;
import org.springframework.data.domain.Persistable;

/** 있었던 승인. 한 번 넣으면 바꾸거나 지우지 않아요. */
@Entity @Table(name = "approval") @IdClass(Approval.Id.class)
public class Approval implements Persistable<Approval.Id> {
    public record Id(String tenantId, String approvalId) implements Serializable { }

    @jakarta.persistence.Id String tenantId;
    @jakarta.persistence.Id String approvalId;
    String riderId;
    String operationName;
    @Column(name = "idem_key") String key;
    String bikeId;
    int heldVersion;

    protected Approval() { }
    Approval(Approve command, String approvalId, int heldVersion) {
        this.tenantId = command.tenantId(); this.approvalId = approvalId; this.riderId = command.riderId();
        this.operationName = Approve.NAME; this.key = command.key(); this.bikeId = command.bikeId(); this.heldVersion = heldVersion;
    }
    Approved toResult() { return new Approved(approvalId, bikeId, heldVersion, "HELD"); }
    @Override public Id getId() { return new Id(tenantId, approvalId); }
    @Override public boolean isNew() { return true; }      // 늘 INSERT예요. 있는지 먼저 조회하지 않아요
}
