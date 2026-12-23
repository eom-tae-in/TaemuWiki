package legacy;                                    // @NullMarked가 없는 옛 패키지

import org.jspecify.annotations.Nullable;

public class OldMembers {
    @Nullable String nick(long id) { return id == 1 ? "momo" : null; }
    String shout(long id) { return nick(id).toUpperCase(); }   // 같은 실수지만 검사 범위 밖
}
