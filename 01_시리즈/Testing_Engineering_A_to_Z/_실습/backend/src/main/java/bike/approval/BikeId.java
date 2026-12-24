package bike.approval;

import jakarta.persistence.*;

/** 자전거는 지역과 번호가 한 쌍이에요. A의 B17과 B의 B17은 다른 자전거예요. */
@Embeddable
public record BikeId(@Column(name = "tenant_id") String tenant, @Column(name = "bike_id") String number) {}
