package ch24;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.List;
import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.Ride;
import ride.Store;

/** 같은 여덟 요청을 "역할만", "범위만", "셋 다" 보는 규칙에 넣어 봐요. 마지막 규칙은 진짜 서버의 답이에요. */
public class RoleScopeOwner {
    // #region ask
    /** 요청 하나에 들어 있는 네 가지 사실. */
    record Ask(String who, String role, String scopes,   // 사람, 업무 역할, 앱의 범위
               boolean write, String rental, String owner) { }

    /** 관리자면 다 되고, 대여자면 자기 것만. 앱이 받은 범위는 안 봐요. */
    static boolean byRole(Ask a) {
        return a.role().equals("MANAGER") || a.who().equals(a.owner());
    }
    /** 토큰의 범위만 봐요. 누구의 것인지는 안 봐요. */
    static boolean byScope(Ask a) {
        return a.scopes().contains(a.write() ? RETURN : READ);
    }
    // #endregion

    public static void main(String[] args) {
        String both = READ + " " + RETURN;
        var asks = List.of(new Ask("u1", "RIDER", READ, false, "R1", "u1"), new Ask("u1", "RIDER", READ, true, "R1", "u1"), new Ask("u1", "RIDER", both, true, "R1", "u1"), new Ask("u1", "RIDER", both, false, "R2", "u2"), new Ask("u1", "RIDER", both, true, "R2", "u2"),
                new Ask("m1", "MANAGER", READ, false, "R2", "u2"), new Ask("m1", "MANAGER", READ, true, "R2", "u2"), new Ask("m1", "MANAGER", both, true, "R2", "u2"));
        try (var s = Web.start(Ride.class)) {
            var db = s.get(JdbcTemplate.class); var key = s.get(JwtEncoder.class);
            int[] w = {26, 14, 11, 11, 14}; row(w, "누가, 무엇을", "앱의 범위", "역할만", "범위만", "셋 다(서버)"); int wrongRole = 0, wrongScope = 0;
            for (var a : asks) {
                Store.reset(db); var app = s.caller().with(Mint.access(key, a.who(), a.scopes())); String path = "/api/tenants/A/rentals/" + a.rental();
                int st = (a.write() ? app.post(path + "/return-requests") : app.get(path)).status(); boolean ok = st < 300;
                if (byRole(a) != ok) wrongRole++; if (byScope(a) != ok) wrongScope++;
                row(w, (a.role().equals("RIDER") ? "대여자 " : "관리자 ") + a.who() + ", " + (a.who().equals(a.owner()) ? "자기 " : a.owner() + "의 ") + (a.write() ? "반납" : "보기"), a.scopes().equals(READ) ? "보기" : "보기+반납", mark(byRole(a), ok), mark(byScope(a), ok), st);
            }
            say(""); say("진짜 답과 다른 줄: 역할만 %d줄, 범위만 %d줄", wrongRole, wrongScope);
        }
    }
    static String mark(boolean said, boolean truth) { return (said ? "됨" : "안 됨") + (said != truth ? " (틀림)" : ""); }
}
