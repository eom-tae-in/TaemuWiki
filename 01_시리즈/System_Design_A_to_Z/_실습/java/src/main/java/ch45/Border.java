package ch45;

import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.util.*;

/** 여덟 사람이 같은 다섯 가지를 시도해요. 기대한 답과 한 칸이라도 다르면 실패로 끝나요. */
public class Border {
    // #region matrix
    static final String[] WHO = {"A의 U1", "A의 U2", "B의 U1", "A운영자", "B운영자", "본사", "위임중", "끝난뒤"};
    static final String[] KEY = {"lab-a-u1", "lab-a-u2", "lab-b-u1", "lab-a-op", "lab-b-op", "lab-hq", "lab-hq", "lab-hq"};
    record Try(String name, String method, String path, int... want) {}
    static List<Try> tries(String region, String ride) {
        return List.of(
            new Try("대여 상세",  "GET",  "/v1/ride-intents/" + ride,                200, 404, 404, 200, 404, 404, 404, 404),
            new Try("검색",       "GET",  "/v1/ops/" + region + "/rides?state=ACTIVE", 403, 403, 403, 200, 404, 404, 200, 404),
            new Try("내보내기",   "GET",  "/v1/ops/" + region + "/rides/export",     403, 403, 403, 200, 404, 404, 200, 404),
            new Try("정비로 빼기", "POST", "/v1/ops/" + region + "/bikes/B18/out-of-service", 403, 403, 403, 204, 404, 404, 204, 404),
            new Try("반납",       "POST", "/v1/rides/" + ride + "/return",           202, 404, 404, 202, 404, 404, 404, 404));
    }
    // #endregion
    static final HttpClient http = HttpClient.newHttpClient();
    static HttpResponse<String> call(String home, String token, String method, String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(home + path)).method(method, HttpRequest.BodyPublishers.noBody())
            .header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofString());
    }

    public static void main(String[] a) throws Exception {                    // 앱의 주소, A의 대여 번호, DB 주소
        String home = a[0], ride = a[1]; int wrong = 0, checked = 0;
        try (var db = java.sql.DriverManager.getConnection(a[2])) {
            var table = new String[5][8];
            for (int who : new int[] {1, 2, 4, 5, 6, 7, 3, 0}) {               // 주인의 반납을 맨 마지막에 해요
                if (who == 6) write(db, "INSERT INTO delegations(holder, tenant_id, reason, granted_by, until_at) VALUES ('HQ:SP1', 'A', '문의 확인', 'A:OP1', now() + interval '1 hour')");
                if (who == 7) write(db, "UPDATE delegations SET until_at = now()");
                int row = 0;
                for (var t : tries("A", ride)) {
                    int got = call(home, KEY[who], t.method(), t.path()).statusCode(); checked++;
                    boolean ok = got == t.want()[who]; if (!ok) wrong++;
                    table[row++][who] = got + (ok ? "" : "(!" + t.want()[who] + ")");
                }
            }
            var head = new StringBuilder(pad("", 13)); for (String w : WHO) head.append(pad(w, 9)); say("%s", head.toString().stripTrailing());
            int row = 0; for (var t : tries("A", ride)) { var line = new StringBuilder(pad(t.name(), 13)); for (String c : table[row++]) line.append(pad(c, 9)); say("%s", line.toString().stripTrailing()); }
            say("확인한 칸 %d개, 기대와 다른 칸 %d개", checked, wrong);
        }
        check(wrong == 0, "경계가 뚫렸어요");
        var others = call(home, "lab-b-u1", "GET", "/v1/ride-intents/" + ride).body(); var none = call(home, "lab-b-u1", "GET", "/v1/ride-intents/R999999").body();
        say("남의 대여와 없는 대여의 답이 같은가: %s", others.replace(ride, "?").equals(none.replace("R999999", "?")) ? "같음" : "다름");
        String forged = call(home, "lab-b-op", "GET", "/v1/ops/B/rides?state=ACTIVE&after=" + ride).body();
        say("B 운영자가 커서에 A의 번호를 넣으면: 대여 %s", String.join(", ", java.util.regex.Pattern.compile("\"id\":(\\d+)").matcher(forged).results().map(m -> "R" + m.group(1)).toList()));
        say("B 운영자가 검색한 개수: %s건", call(home, "lab-b-op", "GET", "/v1/ops/B/rides?state=ACTIVE").body().replaceAll(".*\"total\":(\\d+).*", "$1"));
    }
}
