package pebble.rental;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 대여의 식별자예요. A/R02와 B/R02는 다른 대여예요. */
@Embeddable
public class RentalId implements Serializable {

    @Column(name = "tenant_id", length = 8, nullable = false)
    private String tenantId;

    @Column(name = "rental_id", length = 24, nullable = false)
    private String rentalId;

    protected RentalId() {}

    public RentalId(String tenantId, String rentalId) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.rentalId = Objects.requireNonNull(rentalId);
    }

    public String getTenantId() { return tenantId; }
    public String getRentalId() { return rentalId; }

    @Override public boolean equals(Object o) {
        return this == o || o instanceof RentalId other
                && tenantId.equals(other.tenantId) && rentalId.equals(other.rentalId);
    }

    @Override public int hashCode() { return Objects.hash(tenantId, rentalId); }

    @Override public String toString() { return tenantId + "/" + rentalId; }
}
