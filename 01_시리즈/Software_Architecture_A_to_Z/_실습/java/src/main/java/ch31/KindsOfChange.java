package ch31;

import static kit.Kit.*;

import java.time.Instant;
import tools.jackson.databind.json.JsonMapper;

/** 메시지를 여덟 가지로 바꾸고, 옛 읽는 쪽과 새 읽는 쪽이 진짜로 읽어 봐요. */
public class KindsOfChange {
    enum State { RIDING, RETURNED }
    enum State2 { RIDING, RETURNED, EXTENDED }
    static final long AT = Instant.parse("2026-03-31T14:59:59.999Z").toEpochMilli(); static final JsonMapper json = JsonMapper.shared();

    //#region reader
    /** 옛 읽는 쪽. 필요한 칸만 적어 두고 모르는 칸은 지나쳐요. */
    record Old(String id, Long closedAt, String station, State state) { }

    static String readOld(String message) {
        var m = json.readValue(message, Old.class);
        if (m.closedAt() == null) return "이용 중";
        return Instant.ofEpochMilli(m.closedAt()) + " " + m.station();
    }
    //#endregion
    static final String V1 = "{\"id\":\"R1\",\"closedAt\":%d,\"station\":\"S1\",\"state\":\"RETURNED\"}".formatted(AT), RIGHT = Instant.ofEpochMilli(AT) + " S1";

    record Extra(String id, Long closedAt, String station, State state, String weather) { }
    record Must(String id, Long closedAt, String station, State state, String zone) { Must { if (zone == null) throw new IllegalArgumentException("zone이 없음"); } }
    record Less(String id, Long closedAt, State state) { }
    record Renamed(String id, Long returnedAt, String station, State state) { }
    record Typed(String id, Instant closedAt, String station, State state) { }
    record Wider(String id, Long closedAt, String station, State2 state) { }

    interface Read { String of(String m) throws Exception; }
    static String judge(String message, Read r, String right) {
        String got = attempt(() -> r.of(message)); return got.equals(right) ? "됨" : got.startsWith("실패") ? "오류" : "조용히 틀림";
    }
    static String at(Long ms) { return ms == null ? "이용 중" : Instant.ofEpochMilli(ms).toString(); }

    public static void main(String[] args) {
        int[] w = {30, 24, 24}; row(w, "바꾼 것", "새 메시지를 옛 쪽이", "옛 메시지를 새 쪽이");
        show(w, "없어도 되는 칸 더하기", V1.replace("}", ",\"weather\":\"맑음\"}"), m -> { var x = json.readValue(m, Extra.class); return at(x.closedAt()) + " " + x.station(); }, RIGHT);
        show(w, "꼭 있어야 하는 칸 더하기", V1.replace("}", ",\"zone\":\"Z1\"}"), m -> { var x = json.readValue(m, Must.class); return at(x.closedAt()) + " " + x.station(); }, RIGHT);
        show(w, "칸 빼기 (station)", V1.replace(",\"station\":\"S1\"", ""), m -> at(json.readValue(m, Less.class).closedAt()), RIGHT.replace(" S1", ""));
        show(w, "이름 바꾸기", V1.replace("closedAt", "returnedAt"), m -> { var x = json.readValue(m, Renamed.class); return at(x.returnedAt()) + " " + x.station(); }, RIGHT);
        show(w, "타입 바꾸기 (수 → 글자)", V1.replace("" + AT, "\"" + Instant.ofEpochMilli(AT) + "\""), m -> { var x = json.readValue(m, Typed.class); return x.closedAt() + " " + x.station(); }, RIGHT);
        show(w, "단위 바꾸기 (ms → 초)", V1.replace("" + AT, "" + AT / 1000), m -> { var x = json.readValue(m, Old.class); return Instant.ofEpochSecond(x.closedAt()) + " " + x.station(); }, RIGHT);
        show(w, "고를 수 있는 값 더하기", V1.replace("RETURNED", "EXTENDED"), m -> { var x = json.readValue(m, Wider.class); return at(x.closedAt()) + " " + x.station(); }, RIGHT);
        show(w, "뜻 바꾸기 (잠근 → 받은 시각)", V1.replace("" + AT, "" + (AT + 90_000)), m -> { var x = json.readValue(m, Old.class); return at(x.closedAt() - 90_000) + " " + x.station(); }, RIGHT);
        say(""); say("[조용히 틀린 것이 읽은 시각]"); int[] v = {34, 30};
        row(v, "맞는 답", Instant.ofEpochMilli(AT)); row(v, "이름 바꾼 새 메시지를 옛 쪽이", readOld(V1.replace("closedAt", "returnedAt")));
        row(v, "초로 보낸 새 메시지를 옛 쪽이", Instant.ofEpochMilli(AT / 1000)); row(v, "수로 온 옛 메시지를 새 쪽이", json.readValue(V1, Typed.class).closedAt());
    }
    static void show(int[] w, String what, String v2, Read readNew, String rightNew) { row(w, what, judge(v2, KindsOfChange::readOld, RIGHT), judge(V1, readNew, rightNew)); }
}
