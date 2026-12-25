package ride.rental;

import java.util.List;

/** 지금 빌릴 수 있는 자전거. 답을 받은 순간부터 낡기 시작해요. */
public interface BikesAtStation {
    record Free(String tenant, String station, String bike) { }
    List<Free> all();
}
