package ch30;

import static kit.Kit.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 지자체 B의 옛 시스템이 보낸 반납 기록을 우리 말로 바꿔요. 실제 지자체가 아니라 만든 자료예요. */
public class CityFeed {
    //#region ours
    /** 우리 업무가 쓰는 모양. 이름과 전화번호는 담을 칸이 없어요. */
    record CityReturn(String tenant, String rentalId, String stationId,
                      Instant returnedAt, int meters) { }

    /** 못 바꾼 것은 버리지 않고 까닭과 함께 남겨요. */
    record Held(String reason) { }
    //#endregion

    static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    //#region translate
    /** calledCity는 우리가 접속한 곳이에요. 본문의 말보다 이것을 믿어요. */
    static Object translate(String calledCity, JsonNode in) {
        if (!calledCity.equals(text(in, "city")))
            return new Held("다른 지역의 기록");
        String id = text(in, "rent_no"), station = text(in, "stn_no");
        if (id == null || station == null) return new Held("번호가 없음");
        if (!"2".equals(text(in, "stts"))) return new Held("모르는 상태 코드");
        try {
            var at = LocalDateTime.parse(String.valueOf(text(in, "rtn_dt")), STAMP)
                    .atZone(SEOUL).toInstant();                 // 한국 시각이에요
            int meters = new BigDecimal(text(in, "dist_km"))
                    .movePointRight(3).intValueExact();         // km → m
            return new CityReturn(calledCity, id, station, at, meters);
        } catch (DateTimeParseException e) { return new Held("시각을 못 읽음"); }
    }
    //#endregion

    //#region naive
    /** 이름만 보고 옮긴 첫 구현. */
    static Object copy(JsonNode in) {
        String at = text(in, "rtn_dt");
        return new CityReturn(text(in, "city"), text(in, "rent_no"),
                String.valueOf(in.path("stn_no").asInt()),
                at == null ? NOW : LocalDateTime.parse(at, STAMP)
                        .toInstant(ZoneOffset.UTC),
                (int) in.path("dist_km").asDouble());
    }
    //#endregion
    //#region keep
    /** 보류함에 남길 원문. 남겨도 되는 칸만 골라요. */
    static final List<String> KEEP = List.of(
            "city", "rent_no", "stn_no", "stts", "rtn_dt", "dist_km");

    static String keep(JsonNode in) {
        var out = JsonMapper.shared().createObjectNode();
        for (String k : KEEP) if (in.has(k)) out.set(k, in.get(k));
        return out.toString();
    }
    //#endregion
    static final Instant NOW = Instant.parse("2026-04-02T01:00:00Z");
    static String text(JsonNode n, String k) { var v = n.path(k); return v.isMissingNode() || v.isNull() || v.asString().isBlank() ? null : v.asString(); }

    static final Map<String, String> CASES = new LinkedHashMap<>(); static final Map<String, Object> WANT = new LinkedHashMap<>();
    static void given(String name, String change, Object want) { CASES.put(name, change); WANT.put(name, want); }

    public static void main(String[] args) {
        var json = JsonMapper.shared(); String ok = """
                {"city":"B","rent_no":"R7","stn_no":"0102","stts":"2","rtn_dt":"20260331235959",
                 "dist_km":"1.25","user_nm":"김하늘","phone":"010-0000-0000"}""";
        var right = new CityReturn("B", "R7", "0102", Instant.parse("2026-03-31T14:59:59Z"), 1250);
        given("정상", "", right);
        given("새 칸이 생김", "\"weather\":\"맑음\"", right);
        given("시각이 빠짐", "\"rtn_dt\":null", new Held("시각을 못 읽음"));
        given("모르는 상태 7", "\"stts\":\"7\"", new Held("모르는 상태 코드"));
        given("본문이 A라고 함", "\"city\":\"A\"", new Held("다른 지역의 기록"));
        given("번호가 빈칸", "\"rent_no\":\" \"", new Held("번호가 없음"));
        int[] w = {18, 14, 14}; int a = 0, b = 0; row(w, "계약 시험", "그대로 옮김", "번역함", "번역한 결과");
        for (var c : CASES.entrySet()) {
            var in = json.readTree(ok); if (!c.getValue().isEmpty()) ((tools.jackson.databind.node.ObjectNode) in).setAll((tools.jackson.databind.node.ObjectNode) json.readTree("{" + c.getValue() + "}"));
            Object x = copy(in), y = translate("B", in), want = WANT.get(c.getKey()); if (x.equals(want)) a++; if (y.equals(want)) b++;
            row(w, c.getKey(), x.equals(want) ? "통과" : "실패", y.equals(want) ? "통과" : "실패", y instanceof Held h ? "보류: " + h.reason() : "우리 말로 바뀜");
        }
        row(w, "통과한 수", a + "/" + CASES.size(), b + "/" + CASES.size());
        var in = json.readTree(ok); var x = (CityReturn) copy(in); var y = (CityReturn) translate("B", in); var policy = new ride.rewards.domain.ReturnPolicy();
        say(""); say("[정상 기록 하나를 칸마다 견주면]"); int[] v = {12, 26, 26};
        row(v, "", "그대로 옮김", "번역함"); row(v, "대여소", x.stationId(), y.stationId()); row(v, "반납 시각", x.returnedAt(), y.returnedAt());
        row(v, "거리", x.meters() + "m", y.meters() + "m"); row(v, "받을 점수", policy.quote(x.returnedAt()).points() + "점", policy.quote(y.returnedAt()).points() + "점");
        say(""); say("[보류함에 남긴 원문]"); say(keep(((tools.jackson.databind.node.ObjectNode) json.readTree(ok)).put("stts", "7")).replace(",\"rtn_dt", ",\n \"rtn_dt"));
    }
}
