package pebble.bike;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 비교안. 먼저 행을 잠그고 나서 확인해요. */
@Component("locking")
@Transactional(propagation = Propagation.MANDATORY)
public class LockingBikeHolder implements BikeHolder {

    private final BikeRepository bikes;
    private final ApprovalProbe probe;

    LockingBikeHolder(BikeRepository bikes, ApprovalProbe probe) { this.bikes = bikes; this.probe = probe; }

    // #region locking
    @Override
    public int hold(BikeId id) {
        // 다른 사람이 잠갔으면 여기서 기다려요
        Bike bike = bikes.findLocked(id).orElseThrow(BikeNotFoundException::new);
        probe.reached(ApprovalProbe.Step.BIKE_READ);
        bike.hold();
        bikes.flush();
        return bike.getVersionNo();
    }
    // #endregion
}
