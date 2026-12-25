package ride.rental.application;

import java.time.Instant;
import java.util.*;
import ride.rental.RentalReturned;
import ride.rental.domain.Rental;

/** 대여가 저장소에 바라는 것. */
public interface RentalStore {
    /** 지역의 줄을 잠그고 열려 있는지 돌려줘요. 정지와 대여가 한 줄로 서요. */
    boolean lockRegion(String tenant);
    void setRegion(String tenant, boolean open);
    /** 다음 대여 번호. 지역을 잠근 채로만 불러요. */
    int nextNumber(String tenant);
    Optional<Rental> byKey(String tenant, String rider, String key);
    Optional<Rental> lock(String tenant, String rental);
    Optional<Rental> lockByCommand(String tenant, String command);
    List<Rental> startedBefore(Instant limit);
    boolean reserve(String tenant, String bike);
    void add(Rental rental);
    /** 대여와 자전거의 상태를 함께 바꿔요. */
    void save(Rental rental);
    void enqueue(RentalReturned event, Instant now);
}
