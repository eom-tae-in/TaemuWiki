package cards;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.List;
import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.*;

/** C03: 소속 넷과 대여 셋을 따라가 보고, 앞 시험이 바꾼 것이 뒤 시험에 남는지 봐요. */
public class Baseline {
    static Web.Server s; static JwtEncoder key;
    static int read(String who, String tenant, String id) { return s.caller().with(Mint.access(key, who, READ)).get("/api/tenants/" + tenant + "/rentals/" + id).status(); }
    /** 뒤에 도는 시험: u1은 자기 대여를 읽을 수 있어야 해요. */
    static String after() { return read("u1", "A", "R1") == 200 ? "통과" : "실패"; }
    /** 앞에 도는 시험: u1의 소속을 끝내고 못 읽는지 봐요. */
    static String before(JdbcTemplate db) { Store.member(db, "u1", "A", false); return read("u1", "A", "R1") == 404 ? "통과" : "실패"; }

    public static void main(String[] args) {
        try (var server = Web.start(Ride.class)) {
            s = server; key = s.get(JwtEncoder.class); var db = s.get(JdbcTemplate.class);
            int[] w = {22, 12, 12, 12}; row(w, "소속", "A의 R1", "A의 R2", "B의 R1");
            for (String[] p : new String[][]{{"u1", "A 이용자"}, {"u2", "A 이용자"}, {"m1", "A 관리자"}, {"u3", "B 이용자"}}) row(w, p[0] + " (" + p[1] + ")", read(p[0], "A", "R1"), read(p[0], "A", "R2"), read(p[0], "B", "R1"));
            row(w, "소유자", "u1", "u2", "u3");
            int[] v = {30, 18, 18}; say(""); row(v, "시험을 도는 차례", "앞 시험", "뒤 시험");
            row(v, "처음으로 안 돌려놓음", before(db), after()); Store.reset(db); row(v, "시험마다 처음으로 돌려놓음", before(db), again(db));
            Store.reset(db); String first = after(); row(v, "뒤 시험부터(안 돌려놓음)", before(db), first);
        }
    }
    static String again(JdbcTemplate db) { Store.reset(db); return after(); }
}
