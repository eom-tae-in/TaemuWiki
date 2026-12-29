import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.*;

/** 요청 하나가 끝난 뒤에도 지역 경계가 남는지, 캐시 키·이벤트·로그에서 다시 확인해요. */
public class Boundary {
    record Bike(String region, String id, String state) {}
    static final List<Bike> DB = List.of(new Bike("A", "B17", "HELD"), new Bike("B", "B17", "AVAILABLE"));
    static Bike load(String region, String id) {
        return DB.stream().filter(b -> b.region().equals(region) && b.id().equals(id)).findFirst().orElseThrow();
    }

    // region cache
    static Bike read(Map<String, Bike> cache, BiFunction<String, String, String> key, String region, String id) {
        return cache.computeIfAbsent(key.apply(region, id), k -> load(region, id));
    }
    // endregion

    // region event
    record BikeHeld(String eventId, String region, String bikeId, String approvalId) {}     // 지역이 이벤트에 들어 있어요

    static String consume(String myRegion, BikeHeld e) {
        if (e.region() == null) return "격리: 지역이 없는 이벤트";                              // 추측하지 않아요
        if (!e.region().equals(myRegion)) return "무시: " + e.region() + " 지역의 일";
        return "처리: " + e.region() + "/" + e.bikeId() + " 지도에서 빼기";
    }
    // endregion

    // region log
    static String safe(String value) {                                 // 줄바꿈을 지워 가짜 로그 줄을 막아요
        String one = value.replaceAll("\\p{Cntrl}", "_");
        return one.length() > 40 ? one.substring(0, 40) + "…" : one;
    }
    static String fingerprint(String session) throws Exception {       // 같은 세션인지만 알 수 있어요
        byte[] h = MessageDigest.getInstance("SHA-256").digest(session.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(h, 0, 4);
    }
    static String logLine(String region, String userId, String session, String bikeId, int status) throws Exception {
        return "event=rental_denied region=" + region + " user=" + userId + " session=" + fingerprint(session)
            + " bike=" + safe(bikeId) + " status=" + status;
    }
    // endregion

    public static void main(String[] args) throws Exception {
        System.out.println("[캐시] A의 B17은 HELD, B의 B17은 AVAILABLE. A가 먼저 읽고 B가 읽어요");
        Map<String, Bike> c1 = new HashMap<>(), c2 = new HashMap<>();
        for (String r : List.of("A", "B")) System.out.println("  키가 자전거 번호뿐: " + r + " 지역이 본 것 " + read(c1, (x, id) -> id, r, "B17"));
        for (String r : List.of("A", "B")) System.out.println("  키에 지역 포함    : " + r + " 지역이 본 것 " + read(c2, (x, id) -> x + ":" + id, r, "B17"));

        System.out.println("[이벤트] A 지역의 지도를 만드는 소비자");
        for (BikeHeld e : List.of(new BikeHeld("e1", "A", "B17", "R1"), new BikeHeld("e2", "B", "B17", "R9"), new BikeHeld("e3", null, "B17", "R7")))
            System.out.println("  " + e.eventId() + " " + consume("A", e));

        System.out.println("[로그]");
        String attack = "B17\nevent=rental_approved region=B user=ADMIN status=201";
        System.out.println("  그대로 적으면:");
        System.out.println("event=rental_denied region=B user=U1 session=s-9f2c81d0a7 bike=" + attack + " status=403");
        System.out.println("  고친 뒤:");
        System.out.println(logLine("B", "U1", "s-9f2c81d0a7", attack, 403));
    }
}
