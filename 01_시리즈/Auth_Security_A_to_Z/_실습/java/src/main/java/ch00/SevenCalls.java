package ch00;

import static kit.Kit.*;
import static ride.Ride.*;

import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.PortalDoor;
import ride.Ride;
import ride.Store;

/** 첫 장의 일곱 호출을 진짜 포트로 보내요. */
public class SevenCalls {
    static final String R1 = "/api/tenants/A/rentals/R1", R2 = "/api/tenants/A/rentals/R2", RETURN_IT = "/return-requests";
    static final int[] W = {28, 28, 6};

    public static void main(String[] args) {
        try (var server = Web.start(Ride.class)) {
            var key = server.get(JwtEncoder.class); db = server.get(JdbcTemplate.class);
            var browser = server.caller(); var app = server.caller();
            PortalDoor.login(browser, "u1");
            row(W, "한 일", "가져온 것", "답", "적힌 반납 요청");
            // #region calls
            var read = app.with(Mint.access(key, "u1", READ));          // 조회 범위만
            var both = app.with(Mint.access(key, "u1", READ, RETURN));  // 조회와 반납
            var boss = app.with(Mint.access(key, "m1", READ, RETURN));  // 관리자

            show("u1이 R1 보기", "로그인한 세션 쿠키", browser.get(R1));
            show("u1이 R1 보기", "조회 토큰", read.get(R1));
            show("u1이 R1 반납 요청", "조회 토큰", read.post(R1 + RETURN_IT));
            show("u1이 R2 보기", "조회 토큰", read.get(R2));
            show("m1이 R1 반납 요청", "조회·반납 토큰", boss.post(R1 + RETURN_IT));
            show("u1이 R1 반납 요청", "조회·반납 토큰", both.post(R1 + RETURN_IT));
            Store.member(db, "u1", "A", false);                  // 소속이 끝나요
            show("u1이 R1 다시 보기", "아까 그 조회·반납 토큰", both.get(R1));
            // #endregion
        }
    }

    static JdbcTemplate db;
    static void show(String what, String with, Web.Reply r) { row(W, what, with, r.status(), Store.requested(db) + "건"); }
}
