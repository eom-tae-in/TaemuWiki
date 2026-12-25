package ride.rental;

/** 지역에서 새 대여를 멈추고 다시 열어요. 이미 빌린 자전거의 반납은 멈추지 않아요. */
public interface RegionSwitch {
    void set(String tenant, boolean open);
}
