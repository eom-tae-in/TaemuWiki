package ch07;

import static lab.Lab.*;

import java.util.*;

/** 자전거 A:B21을 폐기했어요. 그 소식을 놓친 화면에는 유령 자전거가 남아요. */
public class Ghost {
    public static void main(String[] args) throws Exception {
        String topic = topic("ghost", 1, "cleanup.policy=compact", "segment.ms=300", "min.cleanable.dirty.ratio=0.01", "delete.retention.ms=1000");
        var screen = new TreeMap<String, String>();
        long next;
        try (var p = producer()) {
            send(p, topic, 0, "A:B17", "9");
            send(p, topic, 0, "A:B21", "1");
            for (var r : all(topic)) apply(screen, r.key(), r.value());
            next = end(topic, 0);
            say("화면이 꺼지기 전 → %s, 다음에 읽을 번호 %d", screen, next);

            send(p, topic, 0, "A:B21", null);                  // 값이 비면 "지워 주세요"예요
            send(p, topic, 0, "A:B17", "10");
            Compact.roll(p, topic);
            await(40, "앞의 상태 정리", () -> all(topic).stream().noneMatch(r -> "1".equals(r.value())));
            say("정리 직후 → 삭제 표시가 %s", tombstones(topic) == 1 ? "아직 남아 있음" : "없음");
            await(60, "삭제 표시 정리", () -> { Compact.roll(p, topic); return tombstones(topic) == 0; });
            say("보존 시간이 지난 뒤 → 삭제 표시가 없음");
        }
        // #region resume
        final long from = next;
        all(topic).stream().filter(r -> r.offset() >= from).forEach(r -> apply(screen, r.key(), r.value()));   // 이어서 읽기
        var fresh = new TreeMap<String, String>();
        all(topic).forEach(r -> apply(fresh, r.key(), r.value()));                                              // 처음부터 읽기
        // #endregion
        say("이어서 읽은 화면 → %s", screen);
        say("처음부터 읽은 화면 → %s", fresh);
    }

    static void apply(Map<String, String> map, String key, String value) {
        if (key.equals("roll")) return;
        if (value == null) map.remove(key); else map.put(key, value);
    }
    static long tombstones(String topic) { return all(topic).stream().filter(r -> r.value() == null).count(); }
}
