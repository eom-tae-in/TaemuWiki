package pebble.bike;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 구현 1. 엔티티를 읽어 바꾸고, 저장할 때 @Version으로 확인해요. */
@Component("version")
@Transactional(propagation = Propagation.MANDATORY)
public class VersionBikeHolder implements BikeHolder {

    private final BikeRepository bikes;
    private final ApprovalProbe probe;

    VersionBikeHolder(BikeRepository bikes, ApprovalProbe probe) { this.bikes = bikes; this.probe = probe; }

    // #region version
    @Override
    public int hold(BikeId id) {
        Bike bike = bikes.findById(id).orElseThrow(BikeNotFoundException::new);
        probe.reached(ApprovalProbe.Step.BIKE_READ);
        bike.hold();                       // 이미 확보됐으면 여기서 거절해요
        bikes.flush();   // UPDATE … where version_no = 읽은 버전. 0행이면 예외예요
        return bike.getVersionNo();        // flush한 뒤에야 올라간 버전이 보여요
    }
    // #endregion
}
