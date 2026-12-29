package ch41;

import static lab.Lab.*;
import java.util.*;

/** 두 시간 꺼져 있던 기기가 켜졌어요. 발송사가 무엇을 들고 있다가 주는지에 따라 화면이 달라져요. 규칙은 발송사 문서의 것을 흉내 냈어요. */
public class Offline {
    record Push(int minute, String text, String topic, int liveMinutes, int version) {}
    // #region keep
    /** 꺼진 동안 발송사가 들고 있을 것: 주제마다 마지막 하나, 그리고 아직 안 지난 것 */
    static List<Push> kept(List<Push> sent, int now, boolean topics, boolean life) {
        var box = new LinkedHashMap<String, Push>();
        for (var p : sent) {
            String key = topics && p.topic != null ? p.topic : "하나씩/" + p.minute;
            box.remove(key); box.put(key, p);                   // 같은 주제면 새것이 자리를 차지해요
        }
        return box.values().stream()
            .filter(p -> !life || now <= p.minute + p.liveMinutes).toList();
    }
    // #endregion
    public static void main(String[] a) {
        var sent = new ArrayList<>(List.of(new Push(0, "대여가 끝났어요. 1,500원이에요", "rental/R1", 1440, 1), new Push(3, "요금이 1,000원으로 바뀌었어요", "rental/R1", 1440, 2),
            new Push(20, "시청역에 자전거가 5대 생겼어요", "station/S7", 10, 1), new Push(35, "시청역에 자전거가 1대 남았어요", "station/S7", 10, 2), new Push(60, "10분 뒤 예약이 끝나요", "hold/H1", 10, 1), new Push(90, "오늘 5,000걸음을 넘었어요", null, 1440, 1)));
        for (var way : new boolean[][] {{false, false}, {true, false}, {true, true}}) {
            var got = new ArrayList<>(kept(sent, 120, way[0], way[1])); say("[%s]", way[1] ? "주제와 수명을 정함" : way[0] ? "주제를 정함" : "모두 들고 있기"); for (var p : got) say("  %s", p.text);
        }
        say(""); var late = new ArrayList<>(sent.subList(0, 2)); Collections.reverse(late);        // 순서는 약속되지 않아요
        String plain = ""; for (var p : late) plain = p.text; int seen = 0; String checked = ""; for (var p : late) if (p.version > seen) { seen = p.version; checked = p.text; }
        say("[순서가 바뀌어 도착]"); say("  온 대로 바꿔 그리면      %s", plain); say("  판 번호를 보고 그리면    %s", checked);
    }
}
