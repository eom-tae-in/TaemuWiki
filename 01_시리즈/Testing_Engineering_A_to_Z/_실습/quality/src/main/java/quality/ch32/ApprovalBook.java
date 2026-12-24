package quality.ch32;

import java.util.*;

/** 자전거 한 대의 승인 장부. 같은 키가 다시 오면 그때의 승인을 돌려줘요. */
public class ApprovalBook {
    private final Map<String, Integer> remembered;
    private boolean held;
    private int version = 7;

    /** limit이 있으면 최근에 쓴 키만 기억해요. 메모리를 아끼려던 결함이에요. */
    public ApprovalBook(int limit) {
        // #region forget
        remembered = new LinkedHashMap<>() {
            @Override protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
                return size() > limit;                  // 결함: 오래된 키를 잊어요
            }
        };
        // #endregion
    }

    public String approve(String key) {
        Integer before = remembered.get(key);
        if (before != null) return "승인 " + before;
        if (held) return "거절";
        held = true;
        remembered.put(key, ++version);
        return "승인 " + version;
    }
    public String giveBack() {
        if (!held) return "거절";
        held = false;
        return "반납 " + ++version;
    }
}
