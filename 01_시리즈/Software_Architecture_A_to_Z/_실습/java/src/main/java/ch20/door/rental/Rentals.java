package ch20.door.rental;

import java.time.Instant;

//#region door
/** 대여 모듈의 문. 밖에서 물어볼 수 있는 것은 이것뿐이에요. */
public interface Rentals {
    /** 끝난 대여의 사실. 표의 칸이 아니라 약속한 말이에요. */
    record Closed(String rentalId, String bike, Instant at) { }

    Closed find(String id);
}
//#endregion
