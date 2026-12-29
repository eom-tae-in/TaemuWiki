package pebble.bike;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 승인의 식별자예요. */
@Embeddable
public class ApprovalId implements Serializable {

    @Column(name = "tenant_id", length = 8, nullable = false)
    private String tenantId;

    @Column(name = "approval_id", length = 24, nullable = false)
    private String approvalId;

    protected ApprovalId() {}

    public ApprovalId(String tenantId, String approvalId) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.approvalId = Objects.requireNonNull(approvalId);
    }

    public String getTenantId() { return tenantId; }
    public String getApprovalId() { return approvalId; }

    @Override public boolean equals(Object o) {
        return this == o || o instanceof ApprovalId other
                && tenantId.equals(other.tenantId) && approvalId.equals(other.approvalId);
    }

    @Override public int hashCode() { return Objects.hash(tenantId, approvalId); }

    @Override public String toString() { return tenantId + "/" + approvalId; }
}
