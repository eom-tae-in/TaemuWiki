package pebble.station;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// #region station-id
/** 대여소의 식별자예요. 지역과 대여소 번호 두 값을 모두 비교해요. */
@Embeddable
public class StationId implements Serializable {

    @Column(name = "tenant_id", length = 8, nullable = false)
    private String tenantId;

    @Column(name = "station_id", length = 8, nullable = false)
    private String stationId;

    protected StationId() {}          // JPA가 조회 결과로 객체를 만들 때 써요

    public StationId(String tenantId, String stationId) {
        this.tenantId = Objects.requireNonNull(tenantId);
        this.stationId = Objects.requireNonNull(stationId);
    }

    public String getTenantId() { return tenantId; }
    public String getStationId() { return stationId; }

    @Override public boolean equals(Object o) {
        return this == o || o instanceof StationId other
                && tenantId.equals(other.tenantId) && stationId.equals(other.stationId);
    }

    @Override public int hashCode() { return Objects.hash(tenantId, stationId); }

    @Override public String toString() { return tenantId + "/" + stationId; }
}
// #endregion
