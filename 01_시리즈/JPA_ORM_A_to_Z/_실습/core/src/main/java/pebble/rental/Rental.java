package pebble.rental;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import pebble.payment.PaymentAttempt;
import pebble.station.Station;

@Entity
@Table(name = "rental")
public class Rental {

    // #region mapping
    @EmbeddedId
    private RentalId id;                                  // tenant_id, rental_id를 써요

    @Column(name = "station_id", length = 8, nullable = false)
    private String stationId;   // station_id를 쓰는 필드는 이것 하나예요

    @ManyToOne(fetch = FetchType.LAZY, optional = false)  // 읽기 전용 연관이에요
    @JoinColumns({
            @JoinColumn(name = "tenant_id", referencedColumnName = "tenant_id",
                    insertable = false, updatable = false),
            @JoinColumn(name = "station_id", referencedColumnName = "station_id",
                    insertable = false, updatable = false)})
    private Station station;
    // #endregion

    @Column(name = "rider_id", length = 24, nullable = false)
    private String riderId;

    @Column(name = "started_utc", nullable = false)
    private Instant startedUtc;

    @Enumerated(EnumType.STRING)
    @Column(name = "ride_state", length = 10, nullable = false)
    private RideState rideState;

    @Column(name = "fee_krw")
    private Integer feeKrw;                               // null은 "아직 모름", 0은 "무료"예요

    // #region attempts
    @OneToMany(mappedBy = "rental")                       // 외래키는 PaymentAttempt 쪽이 갖고 있어요
    @OrderBy("id.attemptId")
    private List<PaymentAttempt> attempts = new ArrayList<>();
    // #endregion

    protected Rental() {}

    private Rental(RentalId id, String riderId, Instant startedUtc) {
        this.id = id;
        this.riderId = riderId;
        this.startedUtc = startedUtc;
        this.rideState = RideState.OPEN;
    }

    /** 대여를 시작해요. 출발 대여소는 대여와 같은 지역이어야 해요. */
    public static Rental open(RentalId id, Station from, String riderId, Instant startedUtc) {
        Rental rental = new Rental(id, riderId, startedUtc);
        rental.departFrom(from);
        return rental;
    }

    // #region depart-from
    /** 외래키를 쓰는 필드와 읽기용 참조를 항상 함께 바꿔요(13장). */
    public void departFrom(Station from) {
        if (!from.getId().getTenantId().equals(id.getTenantId())) {
            throw new IllegalArgumentException("다른 지역의 대여소에서 출발할 수 없어요");
        }
        this.stationId = from.getId().getStationId();
        this.station = from;
    }
    // #endregion

    // #region close
    /** 반납해요. 요금이 0원이어도 반납은 반납이에요. */
    public void close(int feeKrw) {
        if (rideState == RideState.CLOSED)
            throw new IllegalStateException("이미 반납했어요");
        if (feeKrw < 0) throw new IllegalArgumentException("요금은 0원 이상이에요");
        this.rideState = RideState.CLOSED;
        this.feeKrw = feeKrw;
    }
    // #endregion

    public RentalId getId() { return id; }
    public String getStationId() { return stationId; }
    public Station getStation() { return station; }
    public String getRiderId() { return riderId; }
    public Instant getStartedUtc() { return startedUtc; }
    public RideState getRideState() { return rideState; }
    public Integer getFeeKrw() { return feeKrw; }
    public List<PaymentAttempt> getAttempts() { return Collections.unmodifiableList(attempts); }
}
