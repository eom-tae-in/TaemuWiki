package pebble.bike;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "bike")
public class Bike {

    @EmbeddedId
    private BikeId id;

    @Enumerated(EnumType.STRING)
    @Column(name = "bike_state", length = 12, nullable = false)
    private BikeState bikeState;

    @Version                                    // Hibernate가 올려요. 우리 코드는 읽기만 해요(26장)
    @Column(name = "version_no", nullable = false)
    private int versionNo;

    protected Bike() {}

    // #region hold
    /** 자전거를 확보해요. 이미 확보된 자전거면 거절해요. */
    public void hold() {
        if (bikeState != BikeState.AVAILABLE) throw new BikeUnavailableException(id);
        this.bikeState = BikeState.HELD;
    }
    // #endregion

    public BikeId getId() { return id; }
    public BikeState getBikeState() { return bikeState; }
    public int getVersionNo() { return versionNo; }
}
