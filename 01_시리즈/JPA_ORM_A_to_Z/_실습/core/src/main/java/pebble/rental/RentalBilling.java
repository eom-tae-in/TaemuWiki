package pebble.rental;

import java.time.Instant;
import java.util.Map;

import pebble.station.StationId;

// #region fragment
/** 메서드 이름이나 @Query로는 만들기 어려운 조회를 담는 조각이에요. */
public interface RentalBilling {

    /** 기간 안에 시작해 반납까지 끝난 대여의 청구액을 출발 대여소별로 더해요. */
    Map<StationId, Long> billedByStation(String tenantId, Instant from, Instant until);
}
// #endregion
