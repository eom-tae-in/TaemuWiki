package exercise.migration;

import java.util.Map;

/** 고치지 않아요. 다른 팀이 만든 라이브러리라고 생각해요. null에 대한 표시가 없어요. */
public final class MemberBook {
    private final Map<Integer, String> names;

    public MemberBook(Map<Integer, String> names) {
        this.names = names;
    }

    /** 없는 손님이면 null을 줘요. */
    public String findName(int id) {
        return names.get(id);
    }
}
