package capstone.accept;

import static capstone.accept.Lab.*;

import capstone.contract.Contract;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** 권한 행렬과 세 사건. */
final class Stories {
    private Stories() { }

    // ---- L01 권한 행렬 ----
    /** 만료가 가까우면 갱신해서 쓰는 사람. */
    static final class Someone {
        final String id; private Tokens t; private long at;
        Someone(Lab lab, String id) throws Exception { this.id = id; t = id.startsWith("m-") || id.startsWith("o-") ? lab.staff(new Browser(), id) : lab.app(id, "시험"); at = System.nanoTime(); }
        String token() throws Exception { if ((System.nanoTime() - at) / 1e9 > LIFE / 2.0) { t = tokens(refresh(t), t.portal()); at = System.nanoTime(); } return t.access(); }
    }
    // #region matrix
    /** 문서의 표를 읽어 칸마다 한 번씩 불러요. 표와 다르면 실패예요. */
    static void matrix(Lab lab) throws Exception {
        title("L01 권한 행렬: docs/matrix.csv를 그대로 불러 봄");
        var who = new LinkedHashMap<String, Someone>();
        who.put("본인", new Someone(lab, lab.person("RIDER", "A")));
        who.put("이웃", new Someone(lab, lab.person("RIDER", "A")));
        who.put("기사", new Someone(lab, lab.person("TECH", null)));
        who.put("관리자", new Someone(lab, lab.person("MANAGER", "A")));
        who.put("B관리자", new Someone(lab, lab.person("MANAGER", "B")));
        who.put("운영자", new Someone(lab, lab.person("OPERATOR", null)));
        who.put("위임", new Someone(lab, lab.person("OPERATOR", null)));
        String task = api("POST", "/delegations", who.get("위임").token(), WISH).body();
        check("다른 운영자의 위임 승인", 200, api("POST", "/delegations/" + task
                + "/approve", who.get("운영자").token()).status());
        var rows = Files.readAllLines(Path.of("docs/matrix.csv"));
        var head = List.of(rows.getFirst().split(","));
        System.out.println("\n" + pad("동작", 22) + String.join("", head.subList(3, 11)
                .stream().map(h -> pad(h, 8)).toList()));
        int cells = 0, open = 0, undecided = 0;
        for (String row : rows.subList(1, rows.size())) {
            var c = List.of(row.split(",", -1));
            var out = new StringBuilder(pad(c.get(0), 22));
            for (int i = 3; i < 11; i++) {
                var p = who.get(head.get(i));                 // 마지막 칸은 토큰 없음
                String wanted = c.get(i);
                var r = call(lab, who, c.get(1), c.get(2), p == null ? null : p.token());
                boolean unknown = wanted.startsWith("미정");
                boolean ok = wanted.replace("미정 ", "").equals("" + r.status());
                if (!ok) failed++;
                cells++;
                if (r.status() < 300) open++;
                if (unknown) undecided++;
                out.append(pad(r.status() + (ok ? "" : "!=" + wanted)
                        + (unknown ? "?" : ""), 8));
            }
            System.out.println(out.toString().stripTrailing());
        }
        System.out.println("칸 " + cells + "개, 열리는 칸 " + open + "개, 아직 안 정한 칸(?) "
                + undecided + "개는 닫아 둠\n");
        times(lab, who);
    }
    // #endregion
    static final String WISH = "{\"region\":\"A\",\"purpose\":\"요금 문의 확인\",\"minutes\":10}";
    /** 길에 적힌 자리표를 이번 칸만의 새 자료로 바꿔요. 앞 칸이 뒤 칸에 영향을 주지 않아요. */
    private static Got call(Lab lab, Map<String, Someone> who, String method, String path, String token) throws Exception {
        String rider = who.get("본인").id;
        if (path.contains("{대여}")) path = path.replace("{대여}", "R" + lab.bike("A", rider));
        if (path.contains("{일}")) path = path.replace("{일}", job(lab, who.get("기사").id, 1));
        if (path.contains("{위임}")) path = path.replace("{위임}", api("POST", "/delegations", who.get("위임").token(), WISH).body());
        if (method.equals("GET")) return api("GET", path, token);
        if (path.endsWith("/rentals")) return api(method, path, token, "{\"bike\":\"" + lab.bike("A", null) + "\"}", "Idempotency-Key", random());
        if (path.endsWith("/rent-open")) return api(method, path, token, "{\"open\":true}");
        return api(method, path, token, path.equals("/delegations") ? WISH : "{}");
    }
    private static String job(Lab lab, String tech, int hours) throws Exception {
        String id = lab.bike("A", null); run(lab.rental, "INSERT INTO job (region, id, tech, bike, to_place, until_at) VALUES ('A', ?, ?, ?, '시청', DATEADD(HOUR, ?, CURRENT_TIMESTAMP))", id, tech, id, hours); return id;
    }
    // #region times
    /** 같은 사람, 같은 토큰인데 때만 지나면. */
    private static void times(Lab lab, Map<String, Someone> who) throws Exception {
        var tech = who.get("기사");
        var helper = who.get("위임");
        String rental = "/regions/A/rentals/R" + lab.bike("A", who.get("본인").id);
        check("기한이 지난 배정을 끝내기", 404, api("POST", "/jobs/A/"
                + job(lab, tech.id, -1) + "/done", tech.token()).status());
        run(lab.rental, "UPDATE delegation SET until_at = CURRENT_TIMESTAMP "
                + "WHERE operator = ?", helper.id);
        check("위임이 끝난 뒤 보기", 404, api("GET", rental, helper.token()).status());
        String ask = api("POST", "/delegations", helper.token(), WISH).body();
        check("자기 청을 자기가 승인", 404, api("POST", "/delegations/" + ask + "/approve",
                helper.token()).status());
        check("로그인한 지 10분 된 토큰으로 승인", "401 max_age 300", needsLogin(api("POST",
                "/delegations/" + ask + "/approve", forge(who.get("운영자").id, "at+jwt",
                        Contract.API, "rental.inspect", 600))));
    }
    // #endregion
    private static String needsLogin(Got r) { String h = r.headers().firstValue("WWW-Authenticate").orElse(""); return r.status() + (h.contains("insufficient_user_authentication") ? " max_age " + h.replaceAll(".*max_age=\"(\\d+)\".*", "$1") : ""); }

    // ---- L02 따로 떨어진 프로세스 ----
    static void apart(Lab lab) throws Exception {
        title("L02 넷으로 나눈 책임");
        var pids = new HashSet<String>(); for (String n : List.of("auth", "rental", "web", "outside")) pids.add(Files.readString(Path.of(env("RIDE_DIR"), n + ".pid")).strip());
        check("서로 다른 프로세스", 4, pids.size());
        String tables = "SELECT LISTAGG(LOWER(table_name), ' ') WITHIN GROUP (ORDER BY table_name) FROM INFORMATION_SCHEMA.TABLES WHERE table_schema = 'PUBLIC' AND LOWER(table_name) IN ('member', 'social_link', 'login', 'rental', 'ledger', 'membership')";
        check("인가 서버의 표", "login member social_link", one(lab.auth, tables));
        check("대여 서비스의 표", "ledger membership rental", one(lab.rental, tables));
        check("공개키 주소에 비밀 부분이 있나", false, send(PLAIN, "GET", AUTH + "/oauth2/jwks", null).body().contains("\"d\":"));
        // #region apart
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        String door = "/bff/regions/A/rentals/R" + bike + "/return-requests";
        var b = lab.web(who);
        check("화면 서버로 로그인한 사람", "{\"member\":\"" + who + "\"}",
                b.get(WEB + "/bff/me").body());
        check("브라우저가 가진 쿠키", "[XSRF-TOKEN, __Host-web]", names(b, "web"));
        check("쿠키와 답에 토큰(eyJ)이 있나", false, (b.jar.getCookieStore().getCookies()
                + b.get(WEB + "/bff/regions/A/rentals").body()).contains("eyJ"));
        check("CSRF 값 없이 반납", 403, b.post(WEB + door, "").status());
        check("화면에서 반납", 202, b.bff("POST", door).status());
        check("자물쇠까지 닿음", true, until(5_000, () -> moved(bike).equals("1")) >= 0);
        check("화면 서버의 쿠키로 API를 직접", 401, b.get(API + "/regions/A/rentals").status());
        // #endregion
    }
    private static List<String> names(Browser b, String host) { return b.jar.getCookieStore().getCookies().stream().filter(c -> c.getDomain().startsWith(host)).map(c -> c.getName()).sorted().toList(); }

    // ---- L03 지역 중지 ----
    static void region(Lab lab) throws Exception {
        title("L03 지도에는 있는데 빌릴 수 없는 자전거");
        run(lab.rental, "INSERT INTO region (id) VALUES ('C')");
        var boss = new Someone(lab, lab.person("MANAGER", "C")); var rider = new Someone(lab, lab.person("RIDER", "C"));
        String riding = lab.bike("C", rider.id), late = lab.bike("C", rider.id), free = lab.bike("C", null);
        // #region stop
        check("지도에 보이나", true, api("GET", "/map", null).body().contains(free));
        check("관리자가 새 대여를 멈춤", 200, open(boss, false));
        check("보던 자전거를 빌리기", 409, rent(rider, free, random()).status());
        check("다시 읽은 지도에 보이나", false, api("GET", "/map", null).body().contains(free));
        check("타던 자전거의 반납", "202 RETURNING",
                Accept.back("/regions/C/rentals/R" + riding, rider.token()));
        check("자물쇠와 요금까지", "CLOSED 3000", closed(lab, riding));
        lock("silent");
        String door = "/regions/C/rentals/R" + late;
        check("답이 늦는 자물쇠에 두 번 청함", "202 202", api("POST", door
                + "/return-requests", rider.token()).status() + " "
                + api("POST", door + "/return-requests", rider.token()).status());
        until(5_000, () -> "UNKNOWN".equals(lab.state("C", "R" + late)));
        lock("ok");
        check("끝난 뒤", "CLOSED 3000", closed(lab, late));
        check("명령, 움직임, 장부의 줄", "1 1 1", lab.commands(late) + " " + moved(late) + " "
                + one(lab.rental, "SELECT COUNT(*) FROM ledger WHERE rental = ?", "R" + late));
        // #endregion
        race(lab, boss, rider);
        check("다시 열기", 200, open(boss, true)); String key = random();
        check("같은 번호로 두 번 빌리기", "201 200", rent(rider, free, key).status() + " " + rent(rider, free, key).status());
        check("만들어진 대여", "1", one(lab.rental, "SELECT COUNT(*) FROM rental WHERE ask_key = ?", key));
    }
    private static String closed(Lab lab, String bike) throws Exception { until(5_000, () -> "CLOSED".equals(lab.state("C", "R" + bike))); return lab.state("C", "R" + bike) + " " + one(lab.rental, "SELECT fee FROM rental WHERE id = ?", "R" + bike); }
    private static int open(Someone boss, boolean on) throws Exception { return api("PUT", "/regions/C/rent-open", boss.token(), "{\"open\":" + on + "}").status(); }
    private static Got rent(Someone who, String bike, String key) throws Exception { return api("POST", "/regions/C/rentals", who.token(), "{\"bike\":\"" + bike + "\"}", "Idempotency-Key", key); }
    // #region race
    /** 중지와 대여를 같은 순간에 30번. 중지가 확정된 뒤에 시작한 대여가 있으면 실패예요. */
    private static void race(Lab lab, Someone boss, Someone rider)
            throws Exception {
        int won = 0, refused = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 30; i++) {
                String bike = lab.bike("C", null);
                open(boss, true);
                var gate = new CyclicBarrier(2);
                var ask = pool.submit(() -> { gate.await();
                    return rent(rider, bike, random()).status(); });
                var stop = pool.submit(() -> { gate.await();
                    return open(boss, false); });
                stop.get();
                if (ask.get() == 201) won++; else if (ask.get() == 409) refused++;
            }
        }
        check("30번 겨룬 결과의 합", 30, won + refused);
        check("두 결과가 모두 나왔나", true, won > 0 && refused > 0);
        check("중지 뒤에 시작한 대여", "0", one(lab.rental, """
                SELECT COUNT(*) FROM audit a
                 WHERE a.what = 'RENT' AND a.target LIKE 'C/%'
                   AND 'STOP' = (SELECT b.result FROM audit b
                                  WHERE b.what = 'RENT_OPEN' AND b.target = 'C'
                                    AND b.no < a.no
                                  ORDER BY b.no DESC LIMIT 1)"""));
    }
    // #endregion

    // ---- L04 분실 ----
    /** 이어진 연결 하나. 서버가 끝내면 done이 채워져요. */
    private static CompletableFuture<Void> stream(String token) throws Exception {
        var done = new CompletableFuture<Void>(); var opened = new CountDownLatch(1);
        Thread.startVirtualThread(() -> { try { PLAIN.send(HttpRequest.newBuilder(URI.create(API + "/me/stream")).header("Authorization", "Bearer " + token).build(), HttpResponse.BodyHandlers.ofLines()).body().forEach(l -> { if (l.contains("open")) opened.countDown(); }); } catch (Exception e) { /* 끊김 */ } done.complete(null); });
        if (!opened.await(3, TimeUnit.SECONDS)) throw new IllegalStateException("연결이 안 열려요"); return done;
    }
    /** 기기 하나에 딸린 것 모두. */
    record Device(String name, Browser browser, Tokens t, CompletableFuture<Void> line, String push) {
        static Device of(Lab lab, String who, String name) throws Exception {
            var b = new Browser(); var t = tokens(lab.code(b, who, name).exchange()); String push = "push-" + random().substring(0, 8);
            api("PUT", "/me/push-device", t.access(), "{\"token\":\"" + push + "\"}"); return new Device(name, b, t, stream(t.access()), push);
        }
    }
    static void lost(Lab lab) throws Exception {
        title("L04 전화를 잃어버림: 끊기를 청한 순간부터");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who), second = lab.bike("A", who);
        var phone = Device.of(lab, who, "전화"); var tablet = Device.of(lab, who, "태블릿"); var laptop = lab.web(who); var me = tablet.browser();
        check("본인에게 보이는 기기", "[전화, 태블릿, 웹 화면]", me.get(AUTH + "/me/devices").body().replaceAll(".*?\"device\":\"([^\"]+)\"[^}]*}[,\\]]?", "$1, ").replaceAll("^(.*), $", "[$1]"));
        // #region phone
        cut(phone, () -> check("전화만 끊기", 200, me.mine("POST", "/me/devices/"
                + phone.t().sid() + "/end", lab.again()).status()));
        check("태블릿 토큰, 연결, 노트북 화면", "200 이어짐 200", api("GET",
                "/regions/A/rentals", tablet.t().access()).status() + " "
                + (tablet.line().isDone() ? "끊김" : "이어짐") + " "
                + laptop.get(WEB + "/bff/me").status());
        api("POST", "/regions/A/rentals/R" + bike + "/return-requests", tablet.t().access());
        until(5_000, () -> pushed(tablet.push()).size() == 1);
        check("그 뒤의 푸시: 전화, 태블릿", "0 1", pushed(phone.push()).size() + " "
                + pushed(tablet.push()).size());
        // #endregion
        System.out.println();
        // #region all
        cut(tablet, () -> check("모든 기기 끊기", 200,
                me.mine("POST", "/me/end-all", lab.again()).status()));
        long web = until(3_000, () -> laptop.get(WEB + "/bff/me").status() == 401);
        line("노트북: 화면 서버의 세션", web + " ms");
        if (web < 0) failed++;
        check("남은 로그인, 푸시 기기", "0 0", one(lab.auth, "SELECT COUNT(*) FROM login "
                + "WHERE member = ? AND ended_at IS NULL", who) + " " + one(lab.rental,
                "SELECT COUNT(*) FROM push_device WHERE member = ?", who));
        // #endregion
        System.out.println(); slow(lab);
    }
    interface Act { void run() throws Exception; }
    // #region gone
    /** 끊기를 청한 순간을 0으로 두고, 마지막으로 통한 때와 처음 막힌 때를 적어요. */
    private static void cut(Device d, Act end) throws Exception {
        long zero = System.nanoTime();
        var token = CompletableFuture.supplyAsync(() -> {
            long last = 0;
            while (ms(zero) < 5_000) {
                long sent = ms(zero);
                if (status(d) == 401) return "마지막 200 " + last + " ms, 첫 401 "
                        + sent + " ms";
                last = sent;
            }
            return "안 막힘   <- 바란 것: 막힘";
        });
        var line = d.line().orTimeout(5, TimeUnit.SECONDS)
                .handle((v, e) -> e == null
                        ? "끊김 " + ms(zero) + " ms" : "안 끊김");
        end.run();
        long answered = ms(zero);
        check(d.name() + ": 갱신 토큰", 400, refresh(d.t()).status());
        check(d.name() + ": 비밀번호 없이 다시 로그인", false, silent(d.browser()));
        line(d.name() + ": 끊었다는 답이 온 때", answered + " ms");
        line(d.name() + ": 액세스 토큰", token.get());
        line(d.name() + ": 이어진 연결", line.get());
        if (token.get().startsWith("안") || line.get().startsWith("안")) failed++;
    }
    /** 비밀번호를 묻지 않고 새 코드가 나오나요? */
    static boolean silent(Browser b) throws Exception {
        return b.get(askUrl(random() + random(), "s", BACK, "되살아난 전화"),
                "Accept", "text/html").to().toString().startsWith(BACK);
    }
    // #endregion
    private static long ms(long zero) { return (System.nanoTime() - zero) / 1_000_000; }
    private static int status(Device d) { try { Thread.sleep(5); return api("GET", "/regions/A/rentals", d.t().access()).status(); } catch (Exception e) { return -1; } }
    /** 알림이 멈춘 날. 가장 늦게 막히는 때를 재요. */
    private static void slow(Lab lab) throws Exception {
        String who = lab.person("RIDER", "A"); var d = Device.of(lab, who, "전화"); var ops = Accept.operator(lab); ops.mine("POST", "/ops/delivery/false", null);
        d.browser().mine("POST", "/me/end-all", lab.again());
        long line = until((LIFE + 5) * 1_000, () -> d.line().isDone()), token = line + until((SKEW + 5) * 1_000, () -> api("GET", "/regions/A/rentals", d.t().access()).status() == 401);
        ops.mine("POST", "/ops/delivery/true", null);
        check("알림이 멈춘 날의 갱신 토큰", 400, refresh(d.t()).status());
        line("알림이 멈춘 날의 이어진 연결", "%.1f초 (토큰의 기한 %d초)".formatted(line / 1000.0, LIFE));
        line("알림이 멈춘 날의 액세스 토큰", "%.1f초 (기한 %d초 + 오차 %d초)".formatted(token / 1000.0, LIFE, SKEW));
        check("약속한 가장 늦은 때 안", true, line >= 0 && token <= (LIFE + SKEW + 1) * 1_000L);
    }

    // ---- L05 엇갈림 셋 ----
    static void conflicts(Lab lab) throws Exception {
        link(lab); System.out.println(); delay(lab); System.out.println(); stuck(lab);
    }
    static String idToken(String sub, String email) throws Exception { return "\"idToken\":\"" + send(PLAIN, "GET", OUTSIDE + "/social/id-token?" + form("sub", sub, "email", email), null).body() + "\""; }
    private static Got social(Browser b, String idToken) throws Exception { b.get(AUTH + "/login"); return send(b.http, "POST", AUTH + "/social/login", "{" + idToken + "}", "X-XSRF-TOKEN", b.cookie(AUTH, "XSRF-TOKEN")); }
    // #region link
    private static void link(Lab lab) throws Exception {
        title("L05-1 외부 계정과 이미 있는 회원");
        String mine = lab.person("RIDER", "A"), other = lab.person("RIDER", "A");
        String sub = "ext-" + random().substring(0, 6), mail = mine + "@mail.example.test";
        check("이메일만 같은 외부 계정으로 로그인", 409,
                social(new Browser(), idToken(sub, mail)).status());
        check("저절로 생긴 연결", "0", links(lab, sub));
        var me = new Browser(); lab.code(me, mine, "PC");
        check("비밀번호 없이 연결", 403,
                me.mine("POST", "/me/links", "{" + idToken(sub, mail) + "}").status());
        check("비밀번호와 외부 로그인을 함께", 200, me.mine("POST", "/me/links",
                lab.again(idToken(sub, mail))).status());
        var them = new Browser(); lab.code(them, other, "PC");
        check("다른 회원이 같은 외부 계정을 연결", 409, them.mine("POST", "/me/links",
                lab.again(idToken(sub, mail))).status());
        check("연결의 주인", mine,
                one(lab.auth, "SELECT member FROM social_link WHERE subject = ?", sub));
        check("이제 외부 계정으로 로그인", 200,
                social(new Browser(), idToken(sub, "changed@mail.example.test")).status());
        check("연결 끊기", 200, me.mine("POST", "/me/links/end",
                lab.again(idToken(sub, mail))).status());
        check("끊은 뒤 외부 계정으로 로그인", 409,
                social(new Browser(), idToken(sub, mail)).status());
    }
    // #endregion
    private static String links(Lab lab, String sub) throws Exception { return one(lab.auth, "SELECT COUNT(*) FROM social_link WHERE subject = ?", sub); }
    // #region delay
    private static void delay(Lab lab) throws Exception {
        title("L05-2 끊었다는 알림이 멈춘 동안의 민감한 일");
        var asker = new Someone(lab, lab.person("OPERATOR", null));
        String task = api("POST", "/delegations", asker.token(), WISH).body();
        var b = new Browser();
        var boss = lab.staff(b, lab.person("OPERATOR", null));
        var ops = Accept.operator(lab);
        ops.mine("POST", "/ops/delivery/false", null);
        b.mine("POST", "/me/end-all", lab.again());
        check("끊긴 토큰으로 자기 청 적기(보통 일)", 201,
                api("POST", "/delegations", boss.access(), WISH).status());
        check("끊긴 토큰으로 승인(민감한 일)", 401, api("POST", "/delegations/" + task
                + "/approve", boss.access()).status());
        check("승인한 사람", null, one(lab.rental,
                "SELECT approved_by FROM delegation WHERE id = ?", task));
        ops.mine("POST", "/ops/delivery/true", null);
    }
    // #endregion
    // #region stuck
    private static void stuck(Lab lab) throws Exception {
        title("L05-3 자물쇠가 걸리거나 꺼진 채");
        var rider = new Someone(lab, lab.person("RIDER", "A"));
        String jammed = lab.bike("A", rider.id), off = lab.bike("A", rider.id);
        lock("jammed");
        Accept.back("/regions/A/rentals/R" + jammed, rider.token());
        until(5_000, () -> "REVIEW".equals(lab.state("A", "R" + jammed)));
        check("걸린 자물쇠: 상태, 요금", "REVIEW null", now(lab, jammed));
        lock("down");
        Accept.back("/regions/A/rentals/R" + off, rider.token());
        until(5_000, () -> "UNKNOWN".equals(lab.state("A", "R" + off)));
        Thread.sleep(500);
        check("꺼진 자물쇠: 상태, 요금", "UNKNOWN null", now(lab, off));
        lock("ok");
        until(5_000, () -> "CLOSED".equals(lab.state("A", "R" + off)));
        check("다시 켜진 뒤", "CLOSED 3000", now(lab, off));
        check("여러 번 물었어도 움직임, 장부", "1 1", moved(off) + " " + one(lab.rental,
                "SELECT COUNT(*) FROM ledger WHERE rental = ?", "R" + off));
        check("사람이 볼 것으로 남은 대여", "1", one(lab.rental,
                "SELECT COUNT(*) FROM rental WHERE owner = ? AND state = 'REVIEW'", rider.id));
    }
    // #endregion
    private static String now(Lab lab, String bike) throws Exception { return lab.state("A", "R" + bike) + " " + one(lab.rental, "SELECT fee FROM rental WHERE id = ?", "R" + bike); }
}
