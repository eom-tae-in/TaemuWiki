package pebble.rental.search;

import java.util.List;

// #region interface
public interface RentalSearch {

    /** 지역은 필수예요. 조건 객체에 숨기지 않고 매번 넘기게 했어요. */
    List<RentalRow> search(String tenantId, RentalFilter filter, RentalSort sort,
            int limit);
}
// #endregion
