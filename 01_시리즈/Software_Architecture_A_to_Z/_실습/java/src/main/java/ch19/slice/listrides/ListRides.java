package ch19.slice.listrides;

import java.util.List;
import java.util.function.Function;

/** 목록 하나에 필요한 것이 모두 여기 있어요. 규칙이 없어서 조회문과 모양뿐이에요. */
//#region slice
public class ListRides {
    record Line(String id, String station) { }

    static final String SQL = """
            SELECT id, station FROM ride WHERE rider = ? ORDER BY id DESC""";

    public String get(Function<String, List<Line>> db) {
        return db.apply(SQL).toString();
    }
}
//#endregion
