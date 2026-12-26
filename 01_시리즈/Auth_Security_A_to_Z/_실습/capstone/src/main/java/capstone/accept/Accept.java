package capstone.accept;

import static capstone.accept.Lab.*;

import capstone.contract.Contract;
import com.nimbusds.jwt.SignedJWT;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** 인수 시험. 이름을 주면 그것만 돌려요. 바란 것과 다르면 0이 아닌 값으로 끝나요. */
public final class Accept {
    interface Part { void run(Lab lab) throws Exception; }
    public static void main(String[] a) throws Exception {
        var parts = new LinkedHashMap<String, Part>();
        Part[] table = {Accept::login, Accept::cancel, Accept::wrongToken, Accept::neighbor, Accept::sameNumber, Accept::proxy, Accept::sessionOnly, Accept::devices, Accept::membership, Accept::doubleRefresh, Accept::silentLock, Accept::lateNews, Accept::outage, Accept::recovery};
        for (int i = 0; i < table.length; i++) parts.put("" + (i + 1), table[i]);     // 통합 인수 시험 14가지
        parts.put("L01", Stories::matrix); parts.put("L02", Stories::apart); parts.put("L03", Stories::region); parts.put("L04", Stories::lost); parts.put("L05", Stories::conflicts);
        parts.put("api", Papers::api); parts.put("runbook", Papers::runbook); parts.put("ends", Papers::ends);       // 부록에 실을 증거
        var picked = a.length == 0 ? new ArrayList<>(parts.keySet()) : List.of(a[0].equals("table") ? "1 2 3 4 5 6 7 8 9 10 11 12 13 14".split(" ") : a);
        try (var lab = new Lab()) { for (String p : picked) parts.get(p).run(lab); }
        catch (Exception e) { failed++; e.printStackTrace(System.out); }
        System.out.println("\n" + (failed == 0 ? "바란 것과 모두 같아요" : "바란 것과 다른 것 " + failed + "개"));
        System.exit(failed == 0 ? 0 : 1);
    }

    /** 답의 scope에서 openid만 빼면 토큰의 scope와 같아야 해요. 앱은 토큰 안을 안 보고 답만 봐요. */
    private static boolean sameScope(Got answer, Tokens t) throws Exception {
        var told = new TreeSet<>(List.of(answer.json("scope").split(" "))); told.remove("openid");
        return told.equals(new TreeSet<>(SignedJWT.parse(t.access()).getJWTClaimsSet().getStringListClaim("scope")));
    }
    // #region login
    static void login(Lab lab) throws Exception {
        title("1. 등록한 앱의 정상 로그인");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        var code = lab.code(new Browser(), who, "전화");
        check("다른 검증값으로 코드를 바꾸기", 400, code.exchange("x".repeat(43)).status());
        code = lab.code(new Browser(), who, "전화");
        var answer = code.exchange();
        var mine = tokens(answer);
        check("바른 검증값으로 바꾸기", true, mine != null);
        check("ID 토큰의 aud", "[ride-mobile]",
                SignedJWT.parse(mine.id()).getJWTClaimsSet().getAudience());
        check("액세스 토큰의 aud", "[" + Contract.API + "]", mine.claim("aud"));
        check("앱에 알려 준 범위와 토큰의 범위가 같음", true, sameScope(answer, mine));
        check("내 대여를 API에 묻기", 200,
                api("GET", "/regions/A/rentals/R" + bike, mine.access()).status());
        check("같은 코드를 한 번 더", 400, code.exchange().status());
        var r = send(PLAIN, "GET", askUrl(random(), "s", "https://evil.example.test/cb",
                "전화"), null, "Accept", "text/html");
        check("등록 안 한 돌아올 주소", "400 보내지 않음",
                r.status() + (r.to().toString().isEmpty() ? " 보내지 않음" : " 보냄"));
    }
    // #endregion
    static void cancel(Lab lab) throws Exception {
        title("2. 사용자가 로그인을 취소");
        String logins = one(lab.auth, "SELECT COUNT(*) FROM login"), links = one(lab.auth, "SELECT COUNT(*) FROM social_link"), pays = one(lab.rental, "SELECT COUNT(*) FROM ledger");
        var b = new Browser(); var go = b.get(WEB + "/oauth2/authorization/ride").to();
        var r = b.get(WEB + "/login/oauth2/code/ride?" + form("error", "access_denied", "state", param(go, "state")));
        check("취소하고 돌아온 응답", 302, r.status());
        check("화면 서버의 '지금 누구?'", 401, b.get(WEB + "/bff/me").status());
        check("늘어난 로그인, 연결, 장부", "0 0 0", diff(lab.auth, "login", logins) + " " + diff(lab.auth, "social_link", links) + " " + diff(lab.rental, "ledger", pays));
    }
    private static int diff(java.sql.Connection c, String table, String before) throws Exception { return Integer.parseInt(one(c, "SELECT COUNT(*) FROM " + table)) - Integer.parseInt(before); }

    // #region wrong
    static void wrongToken(Lab lab) throws Exception {
        title("3. 다른 용도의 토큰으로 반납하기");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        String door = "/regions/A/rentals/R" + bike + "/return-requests";
        check("ID 토큰", 401, api("POST", door, lab.app(who, "전화").id()).status());
        check("다른 API용 토큰(aud만 다름)", 401, api("POST", door,
                forge(who, "at+jwt", "urn:ride:other", "rental.return")).status());
        check("알림용 토큰(typ만 다름)", 401, api("POST", door,
                forge(who, "secevent+jwt", Contract.API, "rental.return")).status());
        check("대여 상태, 자물쇠 명령, 움직임", "ACTIVE 0 0",
                lab.state("A", "R" + bike) + " " + lab.commands(bike) + " " + moved(bike));
    }
    // #endregion
    static void neighbor(Lab lab) throws Exception {
        title("4. 같은 지역의 다른 시민");
        String owner = lab.person("RIDER", "A"), other = lab.person("RIDER", "A"), bike = lab.bike("A", owner);
        run(lab.rental, "INSERT INTO compensation VALUES ('A', ?, ?, 100, '시험 보상', NULL)", "P" + bike, owner);
        String t = lab.app(other, "전화").access();
        check("한 건", 404, api("GET", "/regions/A/rentals/R" + bike, t).status());
        check("목록", "[]", api("GET", "/regions/A/rentals", t).body());
        check("보상 목록", "[]", api("GET", "/regions/A/compensations", t).body());
        check("반납 요청", 404, api("POST", "/regions/A/rentals/R" + bike + "/return-requests", t).status());
        check("없는 번호의 반납 요청", 404, api("POST", "/regions/A/rentals/none/return-requests", t).status());
    }
    static void sameNumber(Lab lab) throws Exception {
        title("5. 다른 지역의 같은 번호 R1");
        String a = lab.app("u1", "전화").access(), b = lab.app("u3", "전화").access();
        check("A의 시민이 A의 R1, B의 R1", "200 404", api("GET", "/regions/A/rentals/R1", a).status() + " " + api("GET", "/regions/B/rentals/R1", a).status());
        check("B의 시민이 A의 R1, B의 R1", "404 200", api("GET", "/regions/A/rentals/R1", b).status() + " " + api("GET", "/regions/B/rentals/R1", b).status());
        api("POST", "/regions/B/rentals/R1/return-requests", b);
        until(5_000, () -> "CLOSED".equals(lab.state("B", "R1")));
        check("B의 시민이 반납한 뒤 A의 R1, B의 R1", "ACTIVE CLOSED", lab.state("A", "R1") + " " + lab.state("B", "R1"));
    }
    // #region proxy
    static void proxy(Lab lab) throws Exception {
        title("6. 지역 관리자의 대리 반납");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        String boss = lab.person("MANAGER", "A"), door = "/regions/A/rentals/R" + bike;
        check("관리자가 보기", 200, api("GET", door, lab.staff(new Browser(), boss).access())
                .status());
        check("관리자가 받은 토큰으로 반납", 403, api("POST", door + "/return-requests",
                lab.staff(new Browser(), boss).access()).status());
        check("반납 범위까지 적힌 토큰이라면", 404, api("POST", door + "/return-requests",
                forge(boss, "at+jwt", Contract.API, "rental.return")).status());
        check("대여 상태, 자물쇠 명령, 움직임", "ACTIVE 0 0",
                lab.state("A", "R" + bike) + " " + lab.commands(bike) + " " + moved(bike));
    }
    // #endregion
    static void sessionOnly(Lab lab) throws Exception {
        title("7. 인가 서버의 세션만 로그아웃");
        String who = lab.person("RIDER", "A"); var b = new Browser(); var t = tokens(lab.code(b, who, "전화").exchange());
        check("로그아웃", 302, b.bye());
        check("그 세션으로 내 기기 보기", 401, b.get(AUTH + "/me/devices").status());
        check("전에 받은 액세스 토큰", 200, api("GET", "/regions/A/rentals", t.access()).status());
        check("전에 받은 갱신 토큰", 200, refresh(t).status());
    }
    static void devices(Lab lab) throws Exception {
        title("8. 기기 하나 끊기와 모두 끊기");
        String who = lab.person("RIDER", "A"); var phone = lab.app(who, "전화"); var me = new Browser(); var tablet = tokens(lab.code(me, who, "태블릿").exchange());
        check("비밀번호를 틀리면", 403, me.mine("POST", "/me/devices/" + phone.sid() + "/end", "{\"password\":\"x\"}").status());
        check("전화만 끊기", 200, me.mine("POST", "/me/devices/" + phone.sid() + "/end", lab.again()).status());
        check("전화의 액세스 토큰이 막힘", true, until(3_000, () -> api("GET", "/regions/A/rentals", phone.access()).status() == 401) >= 0);
        check("전화의 갱신, 태블릿의 토큰", "400 200", refresh(phone).status() + " " + api("GET", "/regions/A/rentals", tablet.access()).status());
        check("모두 끊기", 200, me.mine("POST", "/me/end-all", lab.again()).status());
        check("태블릿의 액세스 토큰이 막힘", true, until(3_000, () -> api("GET", "/regions/A/rentals", tablet.access()).status() == 401) >= 0);
    }
    // #region membership
    static void membership(Lab lab) throws Exception {
        title("9. 토큰이 살아 있는데 소속만 끝남");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        String t = lab.app(who, "전화").access(), door = "/regions/A/rentals/R" + bike;
        check("끝나기 전", 200, api("GET", door, t).status());
        run(lab.rental, "UPDATE membership SET until_at = CURRENT_TIMESTAMP "
                + "WHERE member = ?", who);
        check("같은 토큰으로 바로 다시", 404, api("GET", door, t).status());
        check("토큰은 여전히 통함(목록은 열리고 비어 있음)", "200 []",
                api("GET", "/regions/A/rentals", t).status() + " "
                        + api("GET", "/regions/A/rentals", t).body());
        check("새로 빌리기", 404, api("POST", "/regions/A/rentals", t,
                "{\"bike\":\"B7\"}", "Idempotency-Key", random()).status());
        check("타고 있던 것의 반납", "202 REVIEW", back(door, t));
    }
    // #endregion
    static String back(String door, String t) throws Exception { var r = api("POST", door + "/return-requests", t); return r.status() + " " + r.json("state"); }

    // #region refresh
    static void doubleRefresh(Lab lab) throws Exception {
        title("10. 두 화면이 같은 갱신 토큰을 동시에");
        String who = lab.person("RIDER", "A");
        var t = lab.app(who, "전화");
        List<Got> both;
        try (var pool = Executors.newFixedThreadPool(2)) {
            var gate = new CountDownLatch(1);
            var asks = List.of(1, 2).stream().map(n -> pool.submit(() -> {
                gate.await();
                return refresh(t);
            })).toList();
            gate.countDown();
            both = List.of(asks.get(0).get(), asks.get(1).get());
        }
        long won = both.stream().filter(r -> r.status() == 200).count();
        check("둘 다 성공한 일은 없음", true, won <= 1);
        long alive = 0;
        for (var r : both) if (r.status() == 200 && refresh(tokens(r)).status() == 200) alive++;
        check("그 뒤에도 쓸 수 있는 갱신 토큰", 0, alive);
        check("표에 적힌 까닭", "갱신 토큰을 다시 씀",
                one(lab.auth, "SELECT why FROM login WHERE member = ?", who));
        check("다시 로그인하면", true, lab.app(who, "전화") != null);
    }
    // #endregion
    // #region silent
    static void silentLock(Lab lab) throws Exception {
        title("11. 자물쇠는 닫혔는데 답이 사라짐");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who), id = "R" + bike;
        String t = lab.app(who, "전화").access();
        lock("silent");
        check("반납 요청", "202 RETURNING", back("/regions/A/rentals/" + id, t));
        until(5_000, () -> "UNKNOWN".equals(lab.state("A", id)));
        check("답이 없는 동안 상태, 요금", "UNKNOWN null", lab.state("A", id) + " "
                + one(lab.rental, "SELECT fee FROM rental WHERE id = ?", id));
        lock("ok");
        until(5_000, () -> "CLOSED".equals(lab.state("A", id)));
        check("다시 물은 뒤 상태, 요금", "CLOSED 3000", lab.state("A", id) + " "
                + one(lab.rental, "SELECT fee FROM rental WHERE id = ?", id));
        check("움직인 횟수, 장부의 줄", "1 1", moved(bike) + " " + one(lab.rental,
                "SELECT COUNT(*) FROM ledger WHERE rental = ?", id));
    }
    // #endregion
    // #region late
    static void lateNews(Lab lab) throws Exception {
        title("12. 끊었다는 알림이 늦음");
        String who = lab.person("RIDER", "A");
        var me = new Browser();
        var phone = tokens(lab.code(me, who, "전화").exchange());
        var ops = operator(lab);
        ops.mine("POST", "/ops/delivery/false", null);
        me.mine("POST", "/me/end-all", lab.again());
        check("끊은 직후 갱신, 액세스", "400 200", refresh(phone).status() + " "
                + api("GET", "/regions/A/rentals", phone.access()).status());
        long seen = until((LIFE + SKEW + 5) * 1_000,
                () -> api("GET", "/regions/A/rentals", phone.access()).status() == 401);
        check("알림 없이도 막히는 때가 약속 안", true, seen > 0 && seen <= (LIFE + SKEW + 1) * 1_000L);
        System.out.println("  약속: 토큰 " + LIFE + "초 + 시계 오차 " + SKEW + "초");
        ops.mine("POST", "/ops/delivery/true", null);
        check("알림이 다시 가면 남은 것", true, until(3_000, () -> "0".equals(
                one(lab.auth, "SELECT COUNT(*) FROM outbox WHERE sent_at IS NULL"))) >= 0);
    }
    // #endregion
    static Browser operator(Lab lab) throws Exception { var b = new Browser(); lab.code(b, "op1", "운영 PC"); return b; }

    // #region outage
    static void outage(Lab lab) throws Exception {
        title("13. 인가 서버가 멈춤");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
        var t = lab.app(who, "전화");
        api("GET", "/regions/A/rentals", t.access());
        cap("stop", "auth");
        check("공개 지도", 200, api("GET", "/map", null).status());
        check("이미 받은 토큰(공개키를 기억함)", 200,
                api("GET", "/regions/A/rentals", t.access()).status());
        cap("stop", "rental");
        cap("start", "rental");                        // 기억이 사라졌어요
        var r = api("GET", "/regions/A/rentals", t.access());
        check("API까지 다시 켜면", "503 Retry-After 5", r.status() + " Retry-After "
                + r.headers().firstValue("Retry-After").orElse("없음"));
        check("그때 공개 지도", 200, api("GET", "/map", null).status());
        check("그때 토큰 없는 요청", 401, api("GET", "/regions/A/rentals", null).status());
        cap("start", "auth");
        check("인가 서버가 돌아온 뒤 갱신", 200, refresh(t).status());
        String now = lab.app(who, "전화").access();
        check("그 뒤 반납", true, until(10_000, () -> api("POST", "/regions/A/rentals/R"
                + bike + "/return-requests", now).status() == 202) >= 0);
    }
    // #endregion
    // #region recovery
    static void recovery(Lab lab) throws Exception {
        title("14. 비밀번호 바꾸기와 서명 키 갈아 끼우기");
        String who = lab.person("RIDER", "A"), next = random();
        var me = new Browser();
        var old = tokens(lab.code(me, who, "전화").exchange());
        check("비밀번호 바꾸기", 200, me.mine("POST", "/me/password",
                lab.again("\"next\":\"" + next + "\"")).status());
        check("옛 비밀번호로 로그인", null, lab.code(new Browser(), who, "전화"));
        check("전에 받은 갱신 토큰", 400, refresh(old).status());
        check("전에 받은 액세스 토큰이 막힘", true, until(3_000, () ->
                api("GET", "/regions/A/rentals", old.access()).status() == 401) >= 0);

        String other = lab.person("RIDER", "A");
        String before = lab.app(other, "전화").access();
        String kid = operator(lab).mine("POST", "/ops/keys/replace", lab.again()).body();
        check("새 키로 바뀜", true, !kid.equals(SignedJWT.parse(before).getHeader().getKeyID()));
        line("바꾼 직후 옛 키의 토큰", api("GET", "/regions/A/rentals", before).status());
        String after = lab.app(other, "전화").access();
        long ms = until(20_000, () ->
                api("GET", "/regions/A/rentals", after).status() == 200);
        check("새 키의 토큰이 7초 안에 통함", true, ms >= 0 && ms < 7_000);
        int last = api("GET", "/regions/A/rentals", before).status();
        check("그 뒤 옛 키의 토큰", "거절", List.of(401, 503).contains(last) ? "거절"
                : last);     // 모르는 키라 다시 받으려다 5초 제한에 걸리면 503이에요
        check("로그와 감사 기록에서 찾은 원문", 0, secrets(lab, next, old, before, after));
    }
    // #endregion
    /** 로그 파일과 감사 표에 토큰과 비밀번호의 원문이 있는지 세요. */
    static int secrets(Lab lab, String password, Tokens old, String... tokens) throws Exception {
        var look = new ArrayList<>(List.of(tokens)); look.addAll(List.of(password, old.access(), old.refresh(), old.id(), env("RIDE_LABPASSWORD"), env("RIDE_WEBSECRET")));
        var all = new StringBuilder();
        for (String n : List.of("auth", "rental", "web", "outside")) all.append(Files.readString(Path.of(env("RIDE_DIR"), n + ".log")));
        for (var c : List.of(lab.auth, lab.rental)) try (var s = c.createStatement(); var r = s.executeQuery("SELECT who || ' ' || what || ' ' || target FROM audit")) { while (r.next()) all.append(r.getString(1)).append('\n'); }
        return (int) look.stream().filter(x -> all.indexOf(x) >= 0).count();
    }
}
