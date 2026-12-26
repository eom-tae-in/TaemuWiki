package ch02;

import static kit.Kit.*;
import static ride.Ride.*;

import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.Ride;
import ride.Store;

/** 거절의 네 얼굴. 상태 번호, 이동할 곳, 인증 안내, 캐시를 함께 봐요. */
public class FourRefusals {
    static final String R1 = "/api/tenants/A/rentals/R1", R2 = "/api/tenants/A/rentals/R2", R9 = "/api/tenants/A/rentals/R9";

    public static void main(String[] args) {
        try (var server = Web.start(Ride.class)) {
            var key = server.get(JwtEncoder.class); var app = server.caller();
            // #region calls
            var u1  = app.with(Mint.access(key, "u1", READ));
            var old = app.with(Mint.token(key, t -> { t.from = -900; t.until = -600; }));

            var page    = app.get("/portal", "Accept", "text/html"); // 사람이 여는 화면
            var nothing = app.get(R1);                               // 토큰 없음
            var expired = old.get(R1);                               // 10분 전에 끝남
            var scope   = u1.post(R1 + "/return-requests");          // 조회 범위뿐
            var others  = u1.get(R2);                                // u2의 대여
            var absent  = u1.get(R9);                                // 없는 대여
            // #endregion
            int[] w = {26, 6, 10, 44};
            row(w, "보낸 요청", "답", "이동", "WWW-Authenticate");
            show(w, "로그인 안 하고 화면 열기", page); show(w, "토큰 없이 API", nothing); show(w, "끝난 토큰으로 API", expired);
            show(w, "범위가 모자란 토큰", scope); show(w, "남의 대여 R2", others); show(w, "없는 대여 R9", absent);
            say("");
            say("# 남의 것과 없는 것은 답이 같은가");
            say("상태 %s, 본문 %s, Cache-Control %s", same(others.status(), absent.status()), same(others.body(), absent.body()), same(others.header("Cache-Control"), absent.header("Cache-Control")));
            say("");
            say("# 캐시에 남겨도 되나");
            for (var r : new Web.Reply[]{nothing, others}) say("%d  Cache-Control: %s", r.status(), r.header("Cache-Control"));
        }
    }
    static String same(Object a, Object b) { return a.equals(b) ? "같음" : "다름"; }
    static void show(int[] w, String what, Web.Reply r) {
        String auth = r.header("WWW-Authenticate").replaceAll(", error_description=\"[^\"]*\"", "").replaceAll(", error_uri=\"[^\"]*\"", "").replaceAll(",? ?resource_metadata=\"[^\"]*\"", " (+안내 주소)");
        row(w, what, r.status(), r.goesTo().isEmpty() ? "-" : r.goesTo(), auth.isEmpty() ? "-" : auth);
    }
}
