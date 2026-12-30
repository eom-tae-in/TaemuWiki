package cases.legacy;

import java.util.Map;

// region legacy
/** 오래된 회원 조회. */
public final class LegacyMembers {
    private static final Map<Long, String> ADDRESSES =
        Map.of(1L, "연남동 12", 2L, "합정동 3");

    public static String addressOf(long id) {
        return ADDRESSES.get(id);
    }
}
// endregion
