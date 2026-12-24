package ch07;

import static lab.Lab.*;

import java.util.*;
import java.util.stream.Collectors;

/** 지도 상태를 정리 토픽에 담아요. 정리 전후로 남은 줄과, 다시 만든 지도를 견줘요. */
public class MapState {
    public static void main(String[] args) throws Exception {
        String topic = topic("map", 1, Compact.FAST);
        try (var p = producer()) {
            // #region write
            send(p, topic, 0, "A:B17", "7 대여 가능");
            send(p, topic, 0, "B:B17", "3 대여 중");
            send(p, topic, 0, "A:B17", "8 대여 중");
            send(p, topic, 0, "A:B21", "1 대여 가능");
            send(p, topic, 0, "A:B17", "9 반납됨");
            send(p, topic, 0, "A:B17", "10 다음 확보");
            // #endregion
            show("정리 전", topic);
            Compact.roll(p, topic);
            await(40, "로그 정리", () -> all(topic).size() <= 4);
            show("정리 뒤", topic);
        }
    }

    static void show(String when, String topic) {
        var map = new TreeMap<String, String>();
        var rows = all(topic).stream().filter(r -> !r.key().equals("roll")).toList();
        // #region rebuild
        for (var r : rows) map.put(r.key(), r.value());        // 뒤에 온 것이 앞의 것을 덮어요
        // #endregion
        say("[%s] 남은 줄 %d개", when, rows.size());
        say("  %s", rows.stream().map(r -> r.offset() + "번 " + r.key() + "=" + r.value().split(" ")[0]).collect(Collectors.joining(", ")));
        say("  다시 만든 지도 %s", map);
    }
}
