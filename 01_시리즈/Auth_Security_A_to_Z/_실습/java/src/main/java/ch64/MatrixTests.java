package ch64;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.*;
import java.util.stream.*;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import ride.*;

/** 권한 표를 시험으로 돌려요. 규칙에 결함을 하나씩 심고, 어떤 시험 묶음이 알아채는지 견줘요. */
public class MatrixTests {
    static final com.nimbusds.jose.jwk.RSAKey key = Keys.newKey(); static JwtEncoder PEN;
    static String defect = "";

    // #region table
    /** 업무 담당과 함께 손으로 적은 표. 코드에서 뽑지 않아요. */
    static final String TABLE = """
            누구              대여  조회 반납 재배치 메모   조회 반납 재배치 메모
            u1 빌린 사람      R1    200  200  403    403    404  404  403    403
            u1 남의 대여를    R8    404  404  403    403    404  404  403    403
            u2 다른 시민      R1    404  404  403    403    404  404  403    403
            u8 소속이 끝남    R8    404  404  403    403    404  404  403    403
            m1 A 관리자       R1    200  403  403    200    404  403  403    404
            m3 B 관리자       R1    404  403  403    404    200  403  403    200
            t1 배정된 기사    R1    404  403  200    403    404  403  404    403
            t2 배정이 끝남    R1    404  403  404    403    404  403  404    403
            o1 위임받은 운영  R1    200  403  403    403    404  403  403    403
            o2 위임이 끝남    R1    404  403  403    403    404  403  403    403
            -- 토큰 없음      R1    401  401  401    401    401  401  401    401
            """;
    // #endregion
    static final String[] ACTIONS = {"read", "return", "move", "note"};
    static final Map<String, String> SCOPES = Map.of("u", "ride.read ride.return", "m", "ride.read ride.note", "t", "ride.read ride.move", "o", "ride.read");
    static final String ALL = "ride.read ride.return ride.move ride.note";

    @Boot @Import({ErrorDoor.class, Doors.class}) static class App {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build(); }
        @Bean JwtDecoder decoder() throws Exception { var d = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return d; }
        @Bean JdbcTemplate db() {
            var db = new JdbcTemplate(new org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder().generateUniqueName(true).setType(org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType.H2).build());
            for (String s : """
                    CREATE TABLE rental (region VARCHAR(4), id VARCHAR(4), owner VARCHAR(4));
                    CREATE TABLE member (who VARCHAR(4), region VARCHAR(4), role VARCHAR(8), until_at DATE);
                    CREATE TABLE job (who VARCHAR(4), region VARCHAR(4), id VARCHAR(4), until_at DATE);
                    CREATE TABLE lent (who VARCHAR(4), region VARCHAR(4), until_at DATE);
                    INSERT INTO rental VALUES ('A','R1','u1'),('A','R8','u8'),('B','R1','u3');
                    INSERT INTO member VALUES ('u1','A','RIDER',CURRENT_DATE+30),('u2','A','RIDER',CURRENT_DATE+30),('u8','A','RIDER',CURRENT_DATE-1),('m1','A','MANAGER',CURRENT_DATE+30),('m3','B','MANAGER',CURRENT_DATE+30);
                    INSERT INTO job VALUES ('t1','A','R1',CURRENT_DATE+1),('t2','A','R1',CURRENT_DATE-1);
                    INSERT INTO lent VALUES ('o1','A',CURRENT_DATE+1),('o2','A',CURRENT_DATE-1)""".split(";")) db.execute(s);
            return db;
        }
    }

    /** 결함을 심는 자리. 이름이 같으면 그 조건을 빼요. */
    static String unless(String name, String condition) { return defect.equals(name) ? "TRUE" : condition; }

    @RestController @RequestMapping("/rentals/{region}/{id}") static class Doors {
        final JdbcTemplate db; Doors(JdbcTemplate db) { this.db = db; }
        void must(Jwt who, String scope, String region, String id, String rule) {
            if (!defect.equals("범위") && !List.of(who.getClaimAsString("scope").split(" ")).contains(scope)) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            String sql = "SELECT COUNT(*) FROM rental r WHERE " + unless("대여의 지역", "r.region = :region") + " AND r.id = :id AND " + rule;
            if (new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(db).queryForObject(sql, Map.of("region", region, "id", id, "who", who.getSubject()), Integer.class) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        static String member(String more) { return "EXISTS (SELECT 1 FROM member m WHERE m.who = :who AND " + unless("소속의 지역", "m.region = r.region") + " AND " + unless("소속의 끝", "m.until_at > CURRENT_DATE") + " AND " + more + ")"; }
        @GetMapping void read(@PathVariable String region, @PathVariable String id, @AuthenticationPrincipal Jwt who) {
            must(who, "ride.read", region, id, "(" + member("(m.role = 'MANAGER' OR (m.role = 'RIDER' AND " + unless("소유자", "r.owner = m.who") + "))") + " OR EXISTS (SELECT 1 FROM lent d WHERE d.who = :who AND d.region = r.region AND " + unless("위임의 끝", "d.until_at > CURRENT_DATE") + "))");
        }
        @PostMapping("/return") void giveBack(@PathVariable String region, @PathVariable String id, @AuthenticationPrincipal Jwt who) { must(who, "ride.return", region, id, member(defect.equals("대리 반납") ? "(m.role = 'MANAGER' OR r.owner = m.who)" : "m.role = 'RIDER' AND r.owner = m.who")); }
        @PostMapping("/move") void move(@PathVariable String region, @PathVariable String id, @AuthenticationPrincipal Jwt who) { must(who, "ride.move", region, id, "EXISTS (SELECT 1 FROM job j WHERE j.who = :who AND j.region = r.region AND j.id = r.id AND " + unless("배정의 끝", "j.until_at > CURRENT_DATE") + ")"); }
        @PostMapping("/note") void note(@PathVariable String region, @PathVariable String id, @AuthenticationPrincipal Jwt who) { must(who, "ride.note", region, id, member("m.role = 'MANAGER'")); }
        // #region photo
        @GetMapping("/photo")                 // 어제 새로 만든 문. 권한을 안 적었어요
        String photo(@PathVariable String region, @PathVariable String id) {
            return "반납 사진";
        }
        // #endregion
    }

    // #region case
    record Case(String who, String region, String id, String action,
                boolean allScopes, int expected) { }

    /** 표의 칸마다 시험 하나. 범위를 다 줘도 사람의 조건은 그대로여야 해요. */
    static List<Case> cases() {
        var out = new ArrayList<Case>();
        for (String line : TABLE.lines().skip(1).toList()) {
            String[] c = line.trim().split("\\s+");
            String[] want = Arrays.copyOfRange(c, c.length - 8, c.length);
            String id = c[c.length - 9];
            for (int i = 0; i < 8; i++) {
                int code = Integer.parseInt(want[i]);
                String region = i < 4 ? "A" : "B", action = ACTIONS[i % 4];
                out.add(new Case(c[0], region, id, action, false, code));
                out.add(new Case(c[0], region, id, action, true,
                        code == 403 ? 404 : code));
            }
        }
        return out;
    }
    // #endregion

    static int call(Web.Server s, Case c) {
        String path = "/rentals/" + c.region + "/" + c.id; var from = c.who.equals("--") ? s.caller() : s.caller().with(Mint.token(PEN, t -> { t.sub = c.who; t.scope = c.allScopes ? ALL : SCOPES.get(c.who.substring(0, 1)); }));
        return (c.action.equals("read") ? from.get(path) : from.post(path + "/" + c.action)).status();
    }

    // #region doors
    /** 켜진 서버의 문을 모두 꺼내 표에 있는 이름과 견줘요. */
    static List<String> notInTable(Web.Server s) {
        return s.get(RequestMappingHandlerMapping.class)
                .getHandlerMethods().keySet().stream()
                .flatMap(m -> m.getPatternValues().stream())
                .filter(p -> p.startsWith("/rentals/"))
                .filter(p -> Stream.of("", "/return", "/move", "/note")
                        .noneMatch(a -> p.equals("/rentals/{region}/{id}" + a)))
                .toList();
    }
    // #endregion

    public static void main(String[] args) {
        PEN = new Keys().encoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(key)));
        try (var s = Web.start(App.class)) {
            var all = cases(); long t0 = System.nanoTime(); long wrong = all.stream().filter(c -> call(s, c) != c.expected).count();
            say("표에서 나온 시험 %d개, 표와 다른 답 %d개, 진짜 HTTP로 %s", all.size(), wrong, System.nanoTime() - t0 < 5e9 ? "5초 안" : "5초 넘음");
            say("  되는 것 %d개, 안 되는 것 %d개", all.stream().filter(c -> c.expected == 200).count(), all.stream().filter(c -> c.expected != 200).count());

            var good = all.stream().filter(c -> c.expected == 200 && !c.allScopes).toList();
            var one = Stream.concat(good.stream(), all.stream().filter(c -> c.who.equals("u2") && c.region.equals("A") && c.action.equals("read") && !c.allScopes)).toList();
            var own = all.stream().filter(c -> !c.allScopes).toList();
            int[] w = {24, 10, 11, 11, 10, 10}; say(""); row(w, "규칙에서 뺀 것", "되는", "+ 거절", "지금 답", "손으로", "+ 범위");
            row(w, "", good.size() + "개", one.size() + "개", all.size() + "개", own.size() + "개", all.size() + "개"); int[] hit = new int[5];
            for (String d : new String[]{"소유자", "소속의 지역", "대여의 지역", "소속의 끝", "배정의 끝", "위임의 끝", "범위", "대리 반납"}) {
                defect = d; var now = all.stream().map(c -> new Case(c.who, c.region, c.id, c.action, c.allScopes, call(s, c))).toList(); var cells = new Object[6]; cells[0] = d.equals("대리 반납") ? "(더한 것) 관리자의 반납" : d; int k = 0;
                for (var set : List.of(good, one, now, own, all)) { long n = set.stream().filter(c -> call(s, c) != c.expected).count(); cells[++k] = n == 0 ? "모름" : n + "칸"; if (n > 0) hit[k - 1]++; } row(w, cells);
            }
            defect = ""; row(w, "알아챈 결함", hit[0] + "/8", hit[1] + "/8", hit[2] + "/8", hit[3] + "/8", hit[4] + "/8");

            say(""); for (String p : notInTable(s)) say("표에 없는 문: %s", p); say("  상관없는 시민 u2가 열어 봄: %d", s.caller().with(Mint.token(PEN, t -> { t.sub = "u2"; t.scope = "ride.read"; })).get("/rentals/A/R1/photo").status());
        }
        System.exit(0);
    }
}
