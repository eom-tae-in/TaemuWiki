package pebble.bike;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 자전거의 식별자예요. 다른 지역에도 같은 번호가 있을 수 있어요. */
@Embeddable
public class BikeId implements Serializable {

    @Column(name = "tenant_id", length = 8, nullable = false)
    private String tenantId;

    @Column(name = "bike_id", length = 24, nullable = false)
    private String bikeId;

    protected BikeId() {}

    public BikeId(String tenantId, String bikeId) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.bikeId = Objects.requireNonNull(bikeId);
    }

    public String getTenantId() { return tenantId; }
    public String getBikeId() { return bikeId; }

    @Override public boolean equals(Object o) {
        return this == o || o instanceof BikeId other
                && tenantId.equals(other.tenantId) && bikeId.equals(other.bikeId);
    }

    @Override public int hashCode() { return Objects.hash(tenantId, bikeId); }

    @Override public String toString() { return tenantId + "/" + bikeId; }
}
