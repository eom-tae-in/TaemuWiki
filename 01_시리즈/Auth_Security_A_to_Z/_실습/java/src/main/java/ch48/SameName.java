package ch48;

import static kit.Kit.*;

import java.util.Map;
import kit.Web;
import ride.PortalDoor;

/** 같은 사람이 전화기와 노트북으로 BFF에 들어와요. 토큰 보관소의 열쇠가 사람인지 세션인지에 따라 달라져요. */
public class SameName {
    /** 브라우저 하나. 웹 서버와 인가 서버에 쿠키 통이 하나씩 있어요. */
    record Browser(Web.Caller web, Web.Caller auth) {
        void login() {
            PortalDoor.login(auth, "u1"); String next = web.get("/oauth2/authorization/ride").header("Location");
            web.get(auth.get(next, "Accept", "text/html").header("Location"));
        }
        String token() { var r = web.get("/bff/fingerprint"); return r.status() == 200 ? r.body() : "" + r.status(); }
        int out() { web.get("/bff/rentals/R1"); return web.post("/bff/logout", Map.of(), "X-XSRF-TOKEN", web.cookies.getOrDefault("XSRF-TOKEN", "")).status(); }
    }
    public static void main(String[] args) {
        int[] w = {42, 18}; String[][] cells = new String[4][2]; int i = 0;
        for (String shelf : new String[]{"default", "session"}) try (var s = Web.start(Bff.App.class, "lab.shelf=" + shelf)) {
            var auth = s.get(Web.Server.class); var phone = new Browser(s.caller(), auth.caller()); var laptop = new Browser(s.caller(), auth.caller());
            phone.login(); String first = phone.token(); laptop.login(); String second = laptop.token();
            cells[0][i] = "" + phone.web.get("/bff/rentals/R1").status(); cells[1][i] = phone.token().equals(second) ? "노트북의 토큰" : phone.token().equals(first) ? "전화기의 토큰" : "?";
            cells[2][i] = "" + phone.out(); cells[3][i] = "" + laptop.web.get("/bff/rentals/R1").status(); i++;
        }
        row(w, "토큰 보관소", "스프링 처음 값", "세션에 둠"); String[] names = {"전화기로 /bff/rentals/R1", "그때 쓴 토큰", "전화기에서 로그아웃", "그 뒤 노트북으로 /bff/rentals/R1"};
        for (int k = 0; k < 4; k++) row(w, names[k], cells[k][0], cells[k][1]);
    }
}
