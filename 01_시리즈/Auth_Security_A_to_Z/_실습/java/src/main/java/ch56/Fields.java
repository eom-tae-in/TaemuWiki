package ch56;

import static kit.Kit.*;
import static ride.Ride.*;

import java.util.*;
import java.util.stream.Collectors;
import kit.*;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.*;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ride.*;

/** 응답과 요청의 칸을 봐요. 표를 그대로 주고받는 길과 보여 줄 칸만 정해 둔 길을 견줘요. 사람과 번호는 모두 지어냈어요. */
public class Fields {
    static com.nimbusds.jose.jwk.RSAKey key = Keys.newKey();

    // #region entity
    /** DB의 한 줄 그대로예요. 밖에 보일 생각으로 만든 것이 아니에요. */
    static class Member {
        public long no;            // 1씩 늘어나는 내부 번호
        public String id, nickname, phone, role;
        public int points, riskScore;                   // 부정 이용 점수
        public String staffMemo;                        // 상담원 메모
    }
    // #endregion
    record Rental(String id, String rider, String bike, String startedAt, int fee, int riskScore, String staffMemo) { }

    // #region views
    /** 이용자에게 보이는 칸. */
    record MyRental(String id, String bike, String startedAt, int fee) { }
    /** 지역 관리자에게 보이는 칸. 누구인지는 가려서. */
    record StaffRental(String id, String bike, String startedAt,
                       String rider, String staffMemo) { }
    /** 이용자가 고칠 수 있는 칸은 하나예요. */
    record EditMe(String nickname) { }
    // #endregion

    @Boot @Import(ErrorDoor.class) static class App {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated()).oauth2ResourceServer(r -> r.jwt(Customizer.withDefaults())).build();
        }
        @Bean JwtDecoder decoder() throws Exception {
            var d = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return d;
        }
        @Bean JdbcTemplate db() {
            var db = new JdbcTemplate(new org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder().generateUniqueName(true).setType(org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType.H2).build());
            db.execute("CREATE TABLE member (no BIGINT, id VARCHAR(8) PRIMARY KEY, nickname VARCHAR(20), phone VARCHAR(20), role VARCHAR(10), points INT, risk_score INT, staff_memo VARCHAR(40))");
            db.execute("CREATE TABLE rental (id VARCHAR(8) PRIMARY KEY, rider VARCHAR(8), bike VARCHAR(8), started_at VARCHAR(20), fee INT, risk_score INT, staff_memo VARCHAR(40))");
            db.update("INSERT INTO member VALUES (48211, 'u1', '하늘', '010-0000-1111', 'RIDER', 320, 12, '환불 문의 잦음'), (48212, 'u2', '바다', '010-0000-2222', 'RIDER', 90, 71, '부정 이용 의심'), (48213, 'm1', '들', '010-0000-3333', 'MANAGER', 0, 0, '')");
            db.update("INSERT INTO rental VALUES ('R1','u1','B17','2026-12-24T09:10',1000,12,''), ('R2','u2','B28','2026-12-24T09:40',0,71,'부정 이용 의심'), ('R3','u1','B30','2026-12-25T08:00',500,12,''), ('R4','u2','B31','2026-12-25T08:20',0,71,'분실 신고')");
            return db;
        }
    }

    /** 표를 그대로 주고받는 길. */
    @RestController @RequestMapping("/raw") static class Raw {
        final JdbcTemplate db; Raw(JdbcTemplate db) { this.db = db; }
        static final RowMapper<Member> MEMBER = (r, n) -> {
            var m = new Member(); m.no = r.getLong("no"); m.id = r.getString("id"); m.nickname = r.getString("nickname"); m.phone = r.getString("phone"); m.role = r.getString("role");
            m.points = r.getInt("points"); m.riskScore = r.getInt("risk_score"); m.staffMemo = r.getString("staff_memo"); return m;
        };
        // #region raw
        @GetMapping("/me")
        Member me(@AuthenticationPrincipal Jwt who) {
            return find(who.getSubject());
        }
        @PatchMapping("/me")
        Member edit(@AuthenticationPrincipal Jwt who, @RequestBody Member body) {
            var m = find(who.getSubject());
            if (body.nickname != null) m.nickname = body.nickname;
            if (body.role != null) m.role = body.role;      // 도구가 만들어 준 복사
            if (body.points != 0) m.points = body.points;
            save(m);
            return m;
        }
        // #endregion
        Member find(String id) { return db.queryForObject("SELECT * FROM member WHERE id = ?", MEMBER, id); }
        void save(Member m) { db.update("UPDATE member SET nickname=?, role=?, points=? WHERE id=?", m.nickname, m.role, m.points, m.id); }

        // 길마다 규칙을 따로 적은 것. 한 건과 목록은 챙겼고, 나머지는 잊었어요.
        @GetMapping("/rentals/{id}") List<Map<String, Object>> one(@PathVariable String id, @AuthenticationPrincipal Jwt who) { return db.queryForList("SELECT * FROM rental WHERE id=? AND rider=?", id, who.getSubject()); }
        @GetMapping("/rentals") List<Map<String, Object>> list(@AuthenticationPrincipal Jwt who) { return db.queryForList("SELECT * FROM rental WHERE rider=?", who.getSubject()); }
        // #region forgot
        @GetMapping("/rentals/count")
        int count() {
            return db.queryForObject("SELECT COUNT(*) FROM rental", Integer.class);
        }
        @GetMapping("/rentals/search")
        int search(@RequestParam String memo) {             // 결과 수만 줘요
            return db.queryForObject("SELECT COUNT(*) FROM rental "
                    + "WHERE staff_memo LIKE ?", Integer.class, memo + "%");
        }
        @GetMapping(value = "/rentals/export", produces = "text/csv")
        String export() {
            return csv(db.queryForList("SELECT * FROM rental"));
        }
        // #endregion
    }

    /** 보여 줄 칸과 보여 줄 줄을 한곳에서 정한 길. */
    @RestController @RequestMapping("/safe") static class Safe {
        final JdbcTemplate db; Safe(JdbcTemplate db) { this.db = db; }
        // #region safe
        record Me(String nickname, int points) { }

        @GetMapping("/me")
        Me me(@AuthenticationPrincipal Jwt who) {
            return db.queryForObject("SELECT nickname, points FROM member "
                            + "WHERE id = ?",
                    (r, n) -> new Me(r.getString(1), r.getInt(2)), who.getSubject());
        }
        @PatchMapping("/me")
        Me edit(@AuthenticationPrincipal Jwt who, @RequestBody EditMe body) {
            db.update("UPDATE member SET nickname = ? WHERE id = ?",
                    body.nickname(), who.getSubject());
            return me(who);
        }
        // #endregion
        // #region scope
        /** 이 사람에게 보이는 대여. 한 건, 목록, 건수, 검색, 내려받기가 모두 여기를 거쳐요. */
        List<Rental> visible(Jwt who) {
            boolean staff = role(who).equals("MANAGER");
            return db.query("SELECT * FROM rental WHERE ? OR rider = ? ORDER BY id",
                    RENTAL, staff, who.getSubject());
        }
        /** 보이는 칸도 한곳에서 골라요. */
        Object view(Jwt who, Rental r) {
            return role(who).equals("MANAGER")
                    ? new StaffRental(r.id, r.bike, r.startedAt,
                                      r.rider.charAt(0) + "**", r.staffMemo)
                    : new MyRental(r.id, r.bike, r.startedAt, r.fee);
        }
        // #endregion
        static final RowMapper<Rental> RENTAL = (r, n) -> new Rental(r.getString("id"), r.getString("rider"), r.getString("bike"), r.getString("started_at"), r.getInt("fee"), r.getInt("risk_score"), r.getString("staff_memo"));
        String role(Jwt who) { return db.queryForObject("SELECT role FROM member WHERE id=?", String.class, who.getSubject()); }
        @GetMapping("/rentals/{id}") Object one(@PathVariable String id, @AuthenticationPrincipal Jwt who) { return visible(who).stream().filter(r -> r.id.equals(id)).findFirst().map(r -> view(who, r)).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)); }
        @GetMapping("/rentals") List<Object> list(@AuthenticationPrincipal Jwt who) { return visible(who).stream().map(r -> view(who, r)).toList(); }
        @GetMapping("/rentals/count") int count(@AuthenticationPrincipal Jwt who) { return visible(who).size(); }
        // #region search
        /** 그 사람에게 안 보이는 칸으로는 찾을 수도 없어요. */
        static final Set<String> SEARCHABLE = Set.of("bike");

        @GetMapping("/rentals/search")
        int search(@RequestParam Map<String, String> by,
                   @AuthenticationPrincipal Jwt who) {
            if (!SEARCHABLE.containsAll(by.keySet()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
            return (int) visible(who).stream()
                    .filter(r -> r.bike.startsWith(by.get("bike"))).count();
        }
        // #endregion
        @GetMapping(value = "/rentals/export", produces = "text/csv") String export(@AuthenticationPrincipal Jwt who) {
            var rows = visible(who).stream().map(r -> (MyRental) view(who, r)).toList();
            return "id,bike,startedAt,fee\n" + rows.stream().map(r -> r.id + "," + r.bike + "," + r.startedAt + "," + r.fee).collect(Collectors.joining("\n"));
        }
    }
    static String csv(List<Map<String, Object>> rows) { return String.join(",", rows.getFirst().keySet()).toLowerCase() + "\n" + rows.stream().map(r -> r.values().stream().map(String::valueOf).collect(Collectors.joining(","))).collect(Collectors.joining("\n")); }
    /** JSON에서 칸 이름만. */
    static String names(String json) { var m = java.util.regex.Pattern.compile("\"([A-Za-z_]+)\":").matcher(json); var all = new LinkedHashSet<String>(); while (m.find()) all.add(m.group(1).toLowerCase().replace("_", "")); return String.join(" ", all); }

    public static void main(String[] args) {
        try (var s = Web.start(new Class<?>[]{App.class, Raw.class, Safe.class})) {
            var db = s.get(JdbcTemplate.class); var pen = new Keys().encoder(new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new com.nimbusds.jose.jwk.JWKSet(key)));
            var u1 = s.caller().with(Mint.access(pen, "u1", READ)); var m1 = s.caller().with(Mint.access(pen, "m1", READ));
            say("u1이 자기 정보를 볼 때 응답에 있는 칸"); say("  표 그대로    %s", names(u1.get("/raw/me").body())); say("  정해 둔 칸   %s", names(u1.get("/safe/me").body()));

            String more = "{\"nickname\":\"하늘2\",\"role\":\"MANAGER\",\"points\":99999}"; int[] w = {28, 6, 12, 12};
            say("\nu1이 별명을 바꾸면서 role과 points를 끼워 보냄"); row(w, "", "답", "role", "points");
            try (var strict = Web.start(new Class<?>[]{App.class, Raw.class, Safe.class}, "spring.jackson.deserialization.fail-on-unknown-properties=true")) {
                Object[][] ways = {{"표 그대로 받음", s, "raw"}, {"고칠 칸만 받음", s, "safe"}, {"모르는 칸이면 거절", strict, "safe"}};
                for (var way : ways) {
                    var to = (Web.Server) way[1]; int status = to.caller().with(Mint.access(pen, "u1", READ)).json("PATCH", "/" + way[2] + "/me", more).status();
                    var after = to.get(JdbcTemplate.class).queryForMap("SELECT role, points FROM member WHERE id='u1'"); row(w, way[0], status, after.get("role"), after.get("points"));
                    to.get(JdbcTemplate.class).update("UPDATE member SET role='RIDER', points=320 WHERE id='u1'");
                }
            }

            int[] v = {34, 24, 20}; say(""); row(v, "u1의 대여는 2건, 모두 4건", "길마다 따로", "한곳에서");
            row(v, "남의 R2 한 건", u1.get("/raw/rentals/R2").body().equals("[]") ? "안 보임" : "보임", u1.get("/safe/rentals/R2").status() == 404 ? "안 보임" : "보임");
            row(v, "목록", u1.get("/raw/rentals").body().split("\\},\\{").length + "건", u1.get("/safe/rentals").body().split("\\},\\{").length + "건");
            row(v, "건수", u1.get("/raw/rentals/count").body() + "건", u1.get("/safe/rentals/count").body() + "건");
            row(v, "상담원 메모가 '부정'으로 시작", u1.get("/raw/rentals/search?memo=" + Web.enc("부정")).body() + "건 있음", u1.get("/safe/rentals/search?memo=" + Web.enc("부정")).status());
            String all = u1.get("/raw/rentals/export").body(), mine = u1.get("/safe/rentals/export").body();
            row(v, "내려받기의 줄과 칸", (all.split("\n").length - 1) + "줄, " + all.split("\n")[0].split(",").length + "칸", (mine.split("\n").length - 1) + "줄, " + mine.split("\n")[0].split(",").length + "칸");

            say("\n같은 R1을 두 사람이 볼 때의 칸"); say("  u1(빌린 사람)     %s", names(u1.get("/safe/rentals/R1").body())); say("  m1(지역 관리자)   %s", names(m1.get("/safe/rentals/R1").body()));
        }
    }
}
