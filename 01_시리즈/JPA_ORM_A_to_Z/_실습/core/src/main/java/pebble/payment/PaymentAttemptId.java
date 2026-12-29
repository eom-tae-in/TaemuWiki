package pebble.payment;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 결제 시도의 식별자예요. */
@Embeddable
public class PaymentAttemptId implements Serializable {

    @Column(name = "tenant_id", length = 8, nullable = false)
    private String tenantId;

    @Column(name = "attempt_id", length = 24, nullable = false)
    private String attemptId;

    protected PaymentAttemptId() {}

    public PaymentAttemptId(String tenantId, String attemptId) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.attemptId = Objects.requireNonNull(attemptId);
    }

    public String getTenantId() { return tenantId; }
    public String getAttemptId() { return attemptId; }

    @Override public boolean equals(Object o) {
        return this == o || o instanceof PaymentAttemptId other
                && tenantId.equals(other.tenantId) && attemptId.equals(other.attemptId);
    }

    @Override public int hashCode() { return Objects.hash(tenantId, attemptId); }

    @Override public String toString() { return tenantId + "/" + attemptId; }
}
