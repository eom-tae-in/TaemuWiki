package ch27;

import static lab.Lab.*;

import java.util.*;

/** F02: 같은 도착 순서 7, 8, 10, 9를 "상태 통지"와 "증감 사건"에 각각 세 가지 방법으로 적용해요. */
public class OldState {
    record Bike(int version, String state, int dockChange) {}
    // 실제로 일어난 순서: 7 대여 중 → 8 반납 → 9 수리 → 10 대여 가능.  정류장 자전거 수는 8에서 +1, 9에서 -1(수리하러 감), 10에서 +1
    static final List<Bike> ARRIVED = List.of(new Bike(7, "대여 중", 0), new Bike(8, "반납됨", +1), new Bike(10, "대여 가능", +1), new Bike(9, "수리 중", -1));

    public static void main(String[] args) throws Exception {
        String topic = topic("old-state", 1);
        try (var p = producer()) { for (var b : ARRIVED) send(p, topic, 0, "A:B17", b.version + "," + b.state + "," + b.dockChange); }
        var got = all(topic).stream().map(r -> r.value().split(",")).map(v -> new Bike(Integer.parseInt(v[0]), v[1], Integer.parseInt(v[2]))).toList();
        say("도착한 순서 %s, 실제 마지막은 10 대여 가능, 정류장 자전거 5대 → 6대", got.stream().map(Bike::version).toList());

        String last = null; int docks = 5;
        for (var b : got) { last = b.version + " " + b.state; docks += b.dockChange; }
        say("온 대로 적용 → 지도 [%s], 자전거 수 %d대", last, docks);

        int seen = 0; docks = 5;
        for (var b : got) {
            // #region guard
            if (b.version() <= seen) continue;                  // 이미 더 새것을 봤어요
            seen = b.version(); last = b.version() + " " + b.state();
            docks += b.dockChange();
            // #endregion
        }
        say("옛것은 버리기 → 지도 [%s], 자전거 수 %d대", last, docks);

        seen = 6; docks = 5; var waiting = new TreeMap<Integer, Bike>(); var diary = new ArrayList<String>();
        for (var b : got) {
            // #region inOrder
            waiting.put(b.version(), b);
            while (waiting.containsKey(seen + 1)) {             // 바로 다음 번호가 왔을 때만 더해요
                docks += waiting.remove(++seen).dockChange();
            }
            // #endregion
            if (!waiting.isEmpty()) diary.add(seen + 1 + "번이 안 와서 " + waiting.keySet() + "을 들고 기다림");
        }
        say("증감은 번호를 이어서 → 자전거 수 %d대, 적용한 데까지 %d번%n  %s", docks, seen, diary);
    }
}
