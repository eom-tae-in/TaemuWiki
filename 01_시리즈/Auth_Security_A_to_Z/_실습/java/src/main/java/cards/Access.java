package cards;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.stream.Collectors;
import kit.Web;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import ride.Mint;
import ride.Ride;
import ride.Store;

/** 과제 A02~A06과 G01~G05. 누가 어떤 범위로 어느 대여를 어떻게 했는지 한 줄씩. */
public class Access {
    static Web.Server server; static JdbcTemplate db; static JwtEncoder key;
    static final int[] W = {6, 24, 14, 6, 26};

    static Web.Reply go(String who, String scope, String what, String rental) { return send(Mint.access(key, who, scope), who, scope, what, rental); }
    static Web.Reply send(String token, String who, String scope, String what, String rental) {
        String[] r = rental.split("의 "); String path = "/api/tenants/" + r[0] + "/rentals/" + r[1]; var app = server.caller().with(token);
        var reply = what.equals("보기") ? app.get(path) : app.post(path + "/return-requests");
        String seen = reply.status() == 200 ? reply.body() : reply.body().isEmpty() ? "본문 없음" : "본문 " + reply.body().length() + "자";
        row(W, who, scope.replace("rental.", ""), rental + " " + what, reply.status(), "적힌 요청 " + Store.requested(db) + "건", seen);
        return reply;
    }

    public static void main(String[] args) {
        try (var s = Web.start(Ride.class)) {
            server = s; db = s.get(JdbcTemplate.class); key = s.get(JwtEncoder.class); String both = READ + " " + RETURN;
            row(W, "누가", "범위", "한 일", "답", "DB", "본문");
            switch (args[0]) {
                case "A02" -> { go("u1", READ, "보기", "A의 R1"); go("u1", READ, "반납", "A의 R1"); go("u1", RETURN, "보기", "A의 R1"); go("u1", RETURN, "반납", "A의 R2"); go("u1", RETURN, "반납", "A의 R1"); }
                case "A03" -> {
                    go("u1", READ, "보기", "A의 R1"); var other = go("u1", READ, "보기", "A의 R2"); var none = go("u1", READ, "보기", "A의 R9");
                    say("R2와 R9의 답: 본문 %s, 머리글 이름 %s", other.body().equals(none.body()) ? "같음" : "다름", names(other).equals(names(none)) ? "같음" : "다름");
                }
                case "A04", "G02" -> { go("u1", READ, "보기", "A의 R1"); go("u3", READ, "보기", "B의 R1"); go("u1", READ, "보기", "B의 R1"); go("u3", READ, "보기", "A의 R1"); }
                case "A05", "G03" -> { go("m1", READ, "보기", "A의 R1"); go("m1", READ, "반납", "A의 R1"); go("m1", both, "반납", "A의 R1"); go("m1", both, "보기", "A의 R2"); go("m1", both, "보기", "B의 R1"); }
                case "A06", "G04" -> {
                    String same = Mint.access(key, "u1", READ, RETURN);
                    send(same, "u1", both, "보기", "A의 R1"); say("-- A 지역 소속을 끝냄: %d줄", Store.member(db, "u1", "A", false));
                    send(same, "u1", both, "보기", "A의 R1"); send(same, "u1", both, "반납", "A의 R1");
                    say("-- 소속을 되살림: %d줄", Store.member(db, "u1", "A", true)); send(same, "u1", both, "보기", "A의 R1");
                }
                case "G01" -> { go("u1", READ, "보기", "A의 R1"); go("u2", READ, "보기", "A의 R1"); go("u1", READ, "보기", "A의 R2"); }
                case "G05" -> { go("u1", READ, "반납", "A의 R1"); go("u1", RETURN, "반납", "A의 R2"); go("u1", RETURN, "반납", "B의 R1"); go("u1", RETURN, "반납", "A의 R1"); say("표시가 바뀐 대여: %s", db.queryForList("SELECT tenant || '의 ' || rental_id FROM rental WHERE requested", String.class)); }
                default -> say("모르는 과제: %s", args[0]);
            }
        }
    }
    static String names(Web.Reply r) { return r.raw().headers().map().keySet().stream().map(String::toLowerCase).filter(n -> !n.equals("date")).sorted().collect(Collectors.joining(",")); }
}
