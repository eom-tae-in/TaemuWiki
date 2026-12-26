package ch60;

import static kit.Kit.*;
import static ride.Ride.*;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kit.*;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ride.*;

/** 무엇을 적고, 무엇을 세고, 무엇을 따로 남기나. 표식(CANARY)을 흘려 보내 어디에 남는지 찾아요. */
public class Events {
    // ---- 1. 표식이 남는 길 ----
    static final Map<String, String> CANARY = new LinkedHashMap<>(Map.of()); static { CANARY.put("토큰", "CANARY-TOKEN"); CANARY.put("쿠키", "CANARY-COOKIE"); CANARY.put("주소의 code", "CANARY-CODE"); CANARY.put("본문의 전화", "CANARY-PHONE"); }
    static final Queue<String> APP = new ConcurrentLinkedQueue<>(), REPORT = new ConcurrentLinkedQueue<>(), FRAME = new ConcurrentLinkedQueue<>();

    @Boot @Import(ErrorDoor.class) static class Open { @Bean SecurityFilterChain all(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().permitAll()).build(); } }
    record Extend(int minutes, String phone) { }
    @RestController static class Places { @GetMapping("/callback") String back(@RequestParam String code) { return "ok"; } @PostMapping("/extend") String extend(@RequestBody Extend e) { return "ok"; } }

    static class Loud {
        // #region loud
        /** 급할 때 넣은 "다 적기". 뺀 것이 없어요. */
        @Bean Filter everything() {
            return (q, r, next) -> {
                var http = (HttpServletRequest) q;
                APP.add(http.getMethod() + " " + http.getRequestURI() + "?"
                        + http.getQueryString() + " " + headers(http));
                next.doFilter(q, r);
                if (((HttpServletResponse) r).getStatus() >= 400)
                    REPORT.add(http.getRequestURI() + " " + headers(http));
            };
        }
        // #endregion
    }
    static String headers(HttpServletRequest q) { return Collections.list(q.getHeaderNames()).stream().map(n -> n + "=" + q.getHeader(n)).collect(Collectors.joining(", ")); }
    @RestControllerAdvice static class Quiet {
        // #region quiet
        /** 받은 값이 든 오류 글은 버리고, 어떤 종류인지만 적어요. */
        @ExceptionHandler
        @org.springframework.web.bind.annotation.ResponseStatus(
                HttpStatus.BAD_REQUEST)
        void unreadable(org.springframework.http.converter
                .HttpMessageNotReadableException e, HttpServletRequest q) {
            String line = q.getMethod() + " /extend BAD_BODY 400";
            APP.add(line);
            REPORT.add(line);
        }
        // #endregion
    }

    // #region nginx
    static final String LOUD = "access_log /dev/stdout;";      // 처음 모양 그대로
    static final String QUIET = """
            log_format quiet '$request_method $uri $status $request_id';
            access_log /dev/stdout quiet;""";
    // #endregion

    static void paths(String name, String nginxLog, Class<?> extra, String... props) throws Exception {
        APP.clear(); REPORT.clear(); FRAME.clear(); Path dir = Files.createTempDirectory("as-tomcat"); var all = new ArrayList<>(List.of("server.tomcat.accesslog.enabled=true", "server.tomcat.accesslog.buffered=false", "server.tomcat.basedir=" + dir)); all.addAll(List.of(props));
        try (var s = Web.start(new Class<?>[]{Open.class, Places.class, extra}, all.toArray(String[]::new))) {
            var web = (Logger) LoggerFactory.getLogger("org.springframework.web"); web.setLevel(Level.WARN); var catcher = new AppenderBase<ILoggingEvent>() { @Override protected void append(ILoggingEvent e) { FRAME.add(e.getFormattedMessage()); } }; catcher.setContext(web.getLoggerContext()); catcher.start(); web.setAdditive(false); web.addAppender(catcher);
            try (var front = new Nginx(nginxLog + "\nserver { listen PORT; location / { proxy_pass http://127.0.0.1:" + s.port() + "; } }")) {
                var c = front.caller().with(CANARY.get("토큰")); c.cookies.put("SESSION", CANARY.get("쿠키"));
                c.get("/callback?code=" + CANARY.get("주소의 code")); c.json("POST", "/extend", "{\"minutes\":\"" + CANARY.get("본문의 전화") + "\",\"phone\":\"" + CANARY.get("본문의 전화") + "\"}"); nap(300);
                String tomcat; try (var f = Files.walk(dir)) { tomcat = f.filter(p -> p.getFileName().toString().startsWith("access_log")).map(p -> { try { return Files.readString(p); } catch (java.io.IOException e) { return ""; } }).collect(Collectors.joining()); }
                int[] w = {26, 10, 10, 14, 14}; row(w, name, CANARY.keySet().toArray());
                var places = new LinkedHashMap<String, String>(); places.put("앱이 적은 로그", String.join("\n", APP)); places.put("톰캣 접근 로그", tomcat); places.put("nginx 접근 로그", front.logs()); places.put("오류 수집 도구", String.join("\n", REPORT)); places.put("스프링이 적은 경고", String.join("\n", FRAME));
                places.forEach((p, text) -> row(w, p, CANARY.values().stream().map(v -> text.isEmpty() ? "기록 없음" : text.contains(v) ? "남음" : "-").toArray()));
            } finally { web.detachAppender(catcher); web.setLevel(Level.OFF); }
        }
    }
    static void row(int[] w, String first, Object[] rest) { var all = new Object[rest.length + 1]; all[0] = first; System.arraycopy(rest, 0, all, 1, rest.length); kit.Kit.row(w, all); }

    // ---- 2. 까닭을 나누기 ----
    // #region decision
    enum Action { READ, RETURN, PORTAL_EDIT }
    enum Why { OK, NO_TOKEN, EXPIRED, WRONG_AUDIENCE, BAD_SIGNATURE, BAD_TOKEN,
               SCOPE, CSRF, NOT_VISIBLE }

    /** 한 줄에 들어갈 수 있는 것은 이것뿐이에요. 자유로운 글은 없어요. */
    record Decision(String trace, Action action, String region, Why why,
                    int status) { }
    // #endregion
    static final Queue<Decision> LOG = new ConcurrentLinkedQueue<>();

    // #region why
    static Why why(Exception e) {
        // 안쪽에 AccessDeniedException이 들어 있어서 먼저 봐요
        if (e instanceof InsufficientAuthenticationException) return Why.NO_TOKEN;
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof JwtValidationException v) {
                String all = v.getErrors().toString();
                return all.contains("expired") ? Why.EXPIRED
                     : all.contains("aud") ? Why.WRONG_AUDIENCE : Why.BAD_TOKEN;
            }
            if (t instanceof BadJwtException b)
                return b.getMessage().contains("signature")
                        ? Why.BAD_SIGNATURE : Why.BAD_TOKEN;
            if (t instanceof CsrfException) return Why.CSRF;
            if (t instanceof AccessDeniedException) return Why.SCOPE;
        }
        return Why.BAD_TOKEN;
    }
    // #endregion
    // #region trace
    static final Pattern TRACE = Pattern.compile(
            "00-([0-9a-f]{32})-[0-9a-f]{16}-0[01]");

    /** 약속한 모양일 때만 이어 써요. 권한의 근거로는 절대 안 써요. */
    static String trace(HttpServletRequest q) {
        String came = q.getHeader("traceparent");
        var m = TRACE.matcher(came == null ? "" : came);
        return m.matches() ? m.group(1)
                : UUID.randomUUID().toString().replace("-", "");
    }
    // #endregion
    static Action action(HttpServletRequest q) { return q.getRequestURI().startsWith("/portal") ? Action.PORTAL_EDIT : q.getMethod().equals("POST") ? Action.RETURN : Action.READ; }
    static String region(HttpServletRequest q) { return q.getRequestURI().contains("/B/") ? "B" : q.getRequestURI().contains("/A/") ? "A" : "-"; }
    static void note(HttpServletRequest q, Why why, int status) { LOG.add(new Decision(trace(q), action(q), region(q), why, status)); }

    static com.nimbusds.jose.jwk.RSAKey key = Keys.newKey(), other = Keys.newKey(); static volatile boolean badDeploy, portalForgot; static final Set<String> MEMBER = ConcurrentHashMap.newKeySet(); static final AtomicInteger TURN = new AtomicInteger();
    @Boot @Import(ErrorDoor.class) static class Api {
        static JwtDecoder by(RSAKey k) { try { var d = NimbusJwtDecoder.withPublicKey(k.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(JwtValidators.createAtJwtValidator().issuer(ISSUER).audience(API).clientId(CLIENT).build()); return d; } catch (Exception e) { throw new IllegalStateException(e); } }
        /** 서버 세 대 가운데 한 대만 잘못된 키로 배포된 것을 흉내 내요. */
        @Bean JwtDecoder decoder() { var good = by(key); var wrong = by(other); return t -> (badDeploy && TURN.getAndIncrement() % 3 == 0 ? wrong : good).decode(t); }
        @Bean @org.springframework.core.annotation.Order(1) SecurityFilterChain portal(HttpSecurity http) throws Exception {
            return http.securityMatcher("/portal/**").csrf(c -> c.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())).authorizeHttpRequests(a -> a.anyRequest().permitAll()).exceptionHandling(e -> e.accessDeniedHandler((q, r, x) -> { note(q, why(x), 403); r.setStatus(403); })).build();
        }
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
            // #region doors
            http.oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                .authenticationEntryPoint((q, r, e) -> {
                    note(q, why(e), 401);                    // 까닭은 안에
                    r.setHeader("WWW-Authenticate", "Bearer");
                    r.setStatus(401);                        // 밖에는 같은 답
                })
                .accessDeniedHandler((q, r, e) -> {
                    note(q, why(e), 403);
                    r.setStatus(403);
                }));
            // #endregion
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.requestMatchers(HttpMethod.GET, "/rentals/**").hasAuthority("SCOPE_" + READ).anyRequest().hasAuthority("SCOPE_" + RETURN)).build();
        }
        @Bean Doors doors() { return new Doors(); }
    }
    @RestController static class Doors {
        @GetMapping("/rentals/{region}/{id}") String read(@PathVariable String region, @PathVariable String id, @AuthenticationPrincipal Jwt who, HttpServletRequest q) {
            if (!MEMBER.contains(region + "/" + who.getSubject()) || !id.equals("R-" + who.getSubject())) { note(q, Why.NOT_VISIBLE, 404); throw new ResponseStatusException(HttpStatus.NOT_FOUND); }
            note(q, Why.OK, 200); return id;
        }
        @PostMapping("/rentals/{region}/{id}/return") void giveBack(HttpServletRequest q) { note(q, Why.OK, 200); }
        @GetMapping("/portal/token") String token(CsrfToken t) { return t.getToken(); }
        @PostMapping("/portal/edit") void edit(HttpServletRequest q) { note(q, Why.OK, 200); }
    }

    // ---- 3. 세기 ----
    static final int USERS = 40; static final JwtEncoder PEN = new Keys().encoder(new ImmutableJWKSet<>(new JWKSet(key)));
    static void traffic(Web.Server s, int times) {
        var portal = s.caller(); String csrf = portal.get("/portal/token").body(); var pool = Executors.newFixedThreadPool(1); var jobs = new ArrayList<Future<?>>();
        for (int k = 0; k < times; k++) for (int i = 0; i < USERS; i++) {
            String who = "u" + i, region = i % 4 == 0 ? "B" : "A"; int n = i;
            jobs.add(pool.submit(() -> { var c = s.caller().with(Mint.token(PEN, t -> { t.sub = who; if (n == 7) t.until = -120; })); for (int j = 0; j < 4; j++) c.get("/rentals/" + region + "/R-" + who); }));
            if (i % 2 == 0) jobs.add(pool.submit(() -> { var c = new Web.Caller(s.url("")); c.cookies.putAll(portal.cookies); if (portalForgot) c.post("/portal/edit"); else c.json("POST", "/portal/edit", "", "X-XSRF-TOKEN", csrf, "X-CSRF-TOKEN", csrf); }));
        }
        for (var j : jobs) try { j.get(); } catch (Exception e) { throw new IllegalStateException(e); } pool.shutdown();
    }
    // #region group
    record Group(Action action, String region) { }

    /** 같은 일, 같은 지역 안에서 그 까닭이 차지하는 몫. 분모가 있어요. */
    static Map<String, double[]> shares(Collection<Decision> window) {
        var total = window.stream().collect(Collectors.groupingBy(
                d -> new Group(d.action, d.region), Collectors.counting()));
        var out = new TreeMap<String, double[]>();
        window.stream().filter(d -> d.why != Why.OK).collect(Collectors.groupingBy(
                d -> List.of(d.action, d.region, d.why), Collectors.counting()))
            .forEach((k, n) -> {
                var group = new Group((Action) k.get(0), (String) k.get(1));
                long all = total.get(group);
                out.put(k.get(0) + " " + k.get(1) + " " + k.get(2),
                        new double[]{n, all});
            });
        return out;
    }
    /** 표본이 충분하고, 몫이 크고, 평소의 세 배가 넘을 때만 깨워요. */
    static boolean wake(double[] now, double usual) {
        return now[1] >= 50 && now[0] / now[1] >= 0.10
                && now[0] / now[1] >= usual * 3;
    }
    // #endregion
    static Map<String, double[]> usual = Map.of();
    static void window(int[] w, String name) {
        var log = List.copyOf(LOG); LOG.clear(); var by = shares(log); String top = "-"; double best = -1; boolean ring = false; long bad = log.stream().filter(d -> d.why != Why.OK).count();
        for (var e : by.entrySet()) { double[] v = e.getValue(); double before = usual.containsKey(e.getKey()) ? usual.get(e.getKey())[0] / usual.get(e.getKey())[1] : 0; if (wake(v, before)) ring = true; double up = v[0] / v[1] - before; if (up > best && up > 0.02) { best = up; top = e.getKey() + " " + (int) v[0] + "/" + (int) v[1]; } }
        kit.Kit.row(w, name, log.size(), c(log, 401), c(log, 403), c(log, 404), bad > 10 ? "울림" : "-", ring ? "울림" : "-", top); if (usual.isEmpty()) usual = by;
    }
    static long c(List<Decision> l, int status) { return l.stream().filter(d -> d.status == status).count(); }

    // ---- 4. 감사 ----
    static java.sql.Connection db;
    // #region audit
    /** 바꾼 일과 그 기록을 한 트랜잭션에. 앞줄의 해시를 물고 가요. */
    static void changeRole(String by, String who, String to, String reason) {
        String from = rows(db, "SELECT role FROM member WHERE id=?", who).get(0);
        write(db, "UPDATE member SET role=? WHERE id=?", to, who);
        append(by, "ROLE", who, from + ">" + to, reason);
    }
    static void append(String by, String what, String who, String change,
                       String reason) {
        var last = rows(db, "SELECT mark FROM audit ORDER BY no DESC LIMIT 1");
        String before = last.isEmpty() ? "" : last.get(0);
        String line = String.join("|", by, what, who, change, reason);
        write(db, "INSERT INTO audit (line, mark) VALUES (?, ?)",
                line, sha(before + line));
    }
    /** 처음부터 다시 이어 봐요. 어디서 끊겼는지 나와요. */
    static String check() {
        String before = "";
        for (String r : rows(db, "SELECT no || '#' || line || '#' || mark "
                + "FROM audit ORDER BY no")) {
            String[] c = r.split("#");
            if (!sha(before + c[1]).equals(c[2])) return c[0] + "번 줄에서 끊김";
            before = c[2];
        }
        return "이어짐";
    }
    // #endregion
    static String same(String outside) { return rows(db, "SELECT mark FROM audit ORDER BY no DESC LIMIT 1").get(0).equals(outside) ? "같음" : "다름"; }
    static String sha(String s) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes())); } catch (Exception e) { throw new IllegalStateException(e); } }
    // #region reader
    static List<String> read(String who, String about) {
        var role = rows(db, "SELECT role FROM member WHERE id=?", who);
        if (!role.contains("AUDITOR"))
            return List.of("403");
        append(who, "AUDIT_READ", about, "-", "문의 대응");   // 본 것도 남아요
        return rows(db, "SELECT line FROM audit WHERE line LIKE ?",
                "%|" + about + "|%");
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        String part = args.length == 0 ? "" : args[0];
        if (part.isEmpty() || part.equals("K02")) { paths("다 적기", LOUD, Loud.class); say(""); paths("고른 것만", QUIET, Quiet.class, "server.tomcat.accesslog.pattern=%m %U %s %D"); }
        if (part.equals("K02")) return;
        for (String r : new String[]{"A", "B"}) for (int i = 0; i < USERS; i++) MEMBER.add(r + "/u" + i);
        try (var s = Web.start(Api.class)) {
            int[] w = {30, 10, 18}; if (part.isEmpty()) {
                say(""); kit.Kit.row(w, "u1이 겪은 일", "밖의 답", "안의 까닭");
                Object[][] tries = {{"정상", Mint.token(PEN, t -> { }), "/rentals/A/R-u1"}, {"토큰을 안 냄", null, "/rentals/A/R-u1"}, {"기한이 지남", Mint.token(PEN, t -> t.until = -120), "/rentals/A/R-u1"}, {"다른 API용 토큰", Mint.token(PEN, t -> t.audience = List.of("https://other.example.test")), "/rentals/A/R-u1"}, {"모르는 키로 서명", Mint.token(new Keys().encoder(new ImmutableJWKSet<>(new JWKSet(other))), t -> { }), "/rentals/A/R-u1"}, {"읽기 범위가 없음", Mint.token(PEN, t -> t.scope = RETURN), "/rentals/A/R-u1"}, {"남의 대여", Mint.token(PEN, t -> { }), "/rentals/A/R-u2"}};
                for (var t : tries) { var c = t[1] == null ? s.caller() : s.caller().with((String) t[1]); int st = c.get((String) t[2]).status(); kit.Kit.row(w, t[0], st, LOG.poll().why); }
                String given = "00-" + "ab".repeat(16) + "-" + "cd".repeat(8) + "-01"; var c = s.caller().with(Mint.token(PEN, t -> { })); c.get("/rentals/A/R-u1", "traceparent", given); say("약속한 모양의 추적 번호: %s", LOG.poll().trace.equals("ab".repeat(16)) ? "이어 씀" : "새로 만듦"); c.get("/rentals/A/R-u1", "traceparent", "u1 ALLOWED 200"); say("아무 글이나 적은 추적 번호: %s", LOG.poll().trace.contains("ALLOWED") ? "그대로 적힘" : "새로 만듦");
            }
            int[] v = {24, 6, 5, 5, 5, 6, 6, 34}; say(""); kit.Kit.row(v, "10분 동안", "요청", "401", "403", "404", "횟수", "몫", "평소보다 는 것"); usual = Map.of(); LOG.clear();
            traffic(s, 1); window(v, "평소"); traffic(s, 5); window(v, "행사로 5배"); badDeploy = true; traffic(s, 1); badDeploy = false; window(v, "한 대만 다른 키"); portalForgot = true; traffic(s, 3); portalForgot = false; window(v, "포털이 CSRF 값을 뺌"); MEMBER.removeIf(m -> m.startsWith("B/")); traffic(s, 2); window(v, "B 지역 소속이 빠짐"); for (int i = 0; i < USERS; i++) MEMBER.add("B/u" + i);
            var night = s.caller().with(Mint.token(PEN, t -> t.until = -120)); for (int i = 0; i < 3; i++) night.get("/rentals/A/R-u1"); s.caller().with(Mint.token(PEN, t -> { })).get("/rentals/A/R-u1"); window(v, "새벽, 4건 가운데 3건");
        }
        if (!part.isEmpty()) return;
        db = h2("ch60"); sql(db, "DROP ALL OBJECTS", "CREATE TABLE member (id VARCHAR(8), role VARCHAR(10))", "CREATE TABLE audit (no INT AUTO_INCREMENT PRIMARY KEY, line VARCHAR(200), mark VARCHAR(64))", "INSERT INTO member VALUES ('u1','RIDER'),('c1','CARE'),('a1','AUDITOR'),('m1','MANAGER')");
        changeRole("m1", "u1", "TECH", "현장 기사 채용"); changeRole("m1", "u1", "MANAGER", "사유 없음"); changeRole("m1", "u1", "TECH", "잘못 줌");
        say(""); say("상담원 c1이 u1의 기록을 봄: %s", read("c1", "u1")); say("감사 담당 a1이 봄: %d줄", read("a1", "u1").size()); say("감사 기록의 줄 수: %s", rows(db, "SELECT COUNT(*) FROM audit").get(0)); String outside = rows(db, "SELECT mark FROM audit ORDER BY no DESC LIMIT 1").get(0); say("이어 보기: %s, 밖에 적어 둔 마지막 표시와 %s", check(), same(outside));
        write(db, "DELETE FROM audit WHERE no = 4"); say("누가 마지막 줄을 지운 뒤: %s, 밖에 적어 둔 마지막 표시와 %s", check(), same(outside));
        write(db, "DELETE FROM audit WHERE no = 2"); say("누가 2번 줄을 지운 뒤: %s", check());
    }
}
