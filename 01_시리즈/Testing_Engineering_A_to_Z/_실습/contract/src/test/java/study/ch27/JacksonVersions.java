package study.ch27;

import java.util.*;

/** 같은 JSON을 Jackson 2와 3의 기본 설정으로 읽어요. 클래스에는 확인하는 코드가 없어요. */
public class JacksonVersions {
    public record Event(String eventId, int points) {}
    interface Read { Event read(String json) throws Exception; }

    public static void main(String[] args) {
        // #region cases
        var cases = new LinkedHashMap<String, String>();
        cases.put("점수가 없음", "{\"eventId\":\"E1\"}");
        cases.put("점수가 글자", "{\"eventId\":\"E1\",\"points\":\"200\"}");
        cases.put("점수가 소수", "{\"eventId\":\"E1\",\"points\":200.5}");
        cases.put("모르는 필드", "{\"eventId\":\"E1\",\"points\":200,\"weather\":\"맑음\"}");
        // #endregion
        Read two = s -> new com.fasterxml.jackson.databind.ObjectMapper().readValue(s, Event.class);
        Read three = s -> new tools.jackson.databind.json.JsonMapper().readValue(s, Event.class);
        System.out.println("Jackson " + com.fasterxml.jackson.databind.cfg.PackageVersion.VERSION + " / Jackson " + tools.jackson.databind.cfg.PackageVersion.VERSION);
        cases.forEach((name, json) -> System.out.printf("%s: %s / %s%n", name, told(two, json), told(three, json)));
    }
    static String told(Read read, String json) {
        try { return read.read(json).points() + "점으로 읽음"; } catch (Exception e) { return "거절"; }
    }
}
