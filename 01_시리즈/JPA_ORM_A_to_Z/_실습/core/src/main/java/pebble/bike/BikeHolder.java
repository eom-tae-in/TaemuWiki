package pebble.bike;

// #region holder
/** 자전거를 확보하고 올라간 버전을 돌려줘요. 진행 중인 트랜잭션 안에서만 불러요. */
public interface BikeHolder {
    int hold(BikeId id);
}
// #endregion
