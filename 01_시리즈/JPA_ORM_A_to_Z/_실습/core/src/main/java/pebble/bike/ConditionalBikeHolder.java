package pebble.bike;

import pebble.bike.BikeRepository.Snapshot;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 구현 2. 엔티티 없이 조건을 단 UPDATE 한 문장으로 확보해요. */
@Component("conditional")
@Transactional(propagation = Propagation.MANDATORY)
public class ConditionalBikeHolder implements BikeHolder {

    private final BikeRepository bikes;
    private final ApprovalProbe probe;

    ConditionalBikeHolder(BikeRepository bikes, ApprovalProbe probe) { this.bikes = bikes; this.probe = probe; }

    // #region conditional
    @Override
    public int hold(BikeId id) {
        Snapshot seen = bikes.look(id).orElseThrow(BikeNotFoundException::new);
        probe.reached(ApprovalProbe.Step.BIKE_READ);
        if (seen.state() != BikeState.AVAILABLE) throw new BikeUnavailableException(id);
        int changed = bikes.holdIf(id, seen.versionNo());
        if (changed == 1) return seen.versionNo() + 1;
        // 0행의 이유는 여기서 단정하지 않아요. 새 트랜잭션에서 처음부터 다시 확인하게 해요
        throw new OptimisticLockingFailureException("읽은 뒤에 자전거가 바뀌었어요");
    }
    // #endregion
}
