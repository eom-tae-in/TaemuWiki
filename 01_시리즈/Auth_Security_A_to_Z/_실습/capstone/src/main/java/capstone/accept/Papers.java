package capstone.accept;

import static capstone.accept.Lab.*;

import capstone.contract.Contract;
import java.net.http.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;

/** 부록에 실을 증거. 계약의 진짜 요청과 응답, 고장 난 상태에 던진 운영 질문이에요. */
final class Papers {
    private Papers() { }

    // ---- 계약: 진짜로 주고받은 것 ----
    /** 토큰과 번호의 원문은 이름표로 바꿔서 찍어요. */
    private static String hide(String s) {
        for (var e : Map.of("access_token", "액세스 토큰", "refresh_token", "갱신 토큰", "id_token", "ID 토큰").entrySet()) s = s.replaceAll("\"" + e.getKey() + "\":\"[^\"]+\"", "\"" + e.getKey() + "\":\"(" + e.getValue() + ")\"");
        return s.replaceAll("eyJ[\\w-]+\\.[\\w-]+\\.[\\w-]+", "(토큰)").replaceAll("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}", "(새 번호)").replaceAll("\"\\d{4}-\\d\\d-\\d\\dT[^\"]+\"", "\"(시각)\"").replace(API, "").replace(AUTH, "(인가 서버)");
    }
    private static String shape(String body) { String b = hide(body).replaceAll(",\"", ", \"").replaceAll("\":", "\": "); return b.length() <= 58 ? b : b.replaceAll("\\{\"", "{\n  \"").replaceAll(", \"", ",\n  \"").replaceAll("\\}", "\n}"); }
    private static Got show(String name, String asked, Got r, String... headers) {
        System.out.println("\n# " + name + "\n" + asked + "\n→ " + r.status());
        for (String h : headers) r.headers().firstValue(h).ifPresent(v -> System.out.println(h + ": " + hide(v).replaceAll("error_description=\"[^\"]*\"", "error_description=\"(영어 설명)\"").replaceAll(", (resource_metadata|error_description|error_uri)=", ",\n  $1=").replace("Bearer resource_", "Bearer\n  resource_")));
        if (!r.body().isBlank()) System.out.println(shape(r.body()));
        return r;
    }
    private static final String TOKEN = "Authorization: Bearer (액세스 토큰)", WHY = "WWW-Authenticate";

    static void api(Lab lab) throws Exception {
        title("계약의 진짜 요청과 응답. 토큰과 번호는 이름표로 바꿈");
        String who = lab.person("RIDER", "A"), bike = lab.bike("A", who), free = lab.bike("A", null), door = "/regions/A/rentals", id = door + "/R" + bike;
        var boss = lab.staff(new Browser(), lab.person("MANAGER", "A"));
        var first = show("코드를 토큰으로", "POST /oauth2/token\ngrant_type=authorization_code&client_id=ride-mobile\n&code=(코드)&code_verifier=(검증값)&redirect_uri=(등록한 주소)",
                lab.code(new Browser(), who, "전화").exchange(), "Cache-Control");
        var t = tokens(first);
        var next = tokens(show("갱신", "POST /oauth2/token\ngrant_type=refresh_token&client_id=ride-mobile\n&refresh_token=(갱신 토큰)", refresh(t)));
        show("빌린 사람이 보는 대여", "GET " + id + "\n" + TOKEN, Lab.api("GET", id, next.access()), "Cache-Control");
        show("지역 관리자가 보는 같은 대여", "GET " + id + "\n" + TOKEN, Lab.api("GET", id, boss.access()));
        String ask = "{\"bike\":\"" + free + "\"}", asked = "POST " + door + "\n" + TOKEN + "\nIdempotency-Key: (요청 번호)\n" + ask;
        String key = random();
        show("새로 빌리기", asked, Lab.api("POST", door, next.access(), ask, "Idempotency-Key", key));
        show("같은 번호로 한 번 더", asked, Lab.api("POST", door, next.access(), ask, "Idempotency-Key", key));
        show("그사이 나간 자전거", asked, Lab.api("POST", door, next.access(), ask, "Idempotency-Key", random()));
        show("반납", "POST " + id + "/return-requests\n" + TOKEN, Lab.api("POST", id + "/return-requests", next.access()));
        until(5_000, () -> "CLOSED".equals(lab.state("A", "R" + bike)));
        show("끝난 뒤 한 번 더 반납", "POST " + id + "/return-requests\n" + TOKEN, Lab.api("POST", id + "/return-requests", next.access()));

        show("토큰 없이", "GET " + door, Lab.api("GET", door, null), WHY);
        show("못 받는 토큰(ID 토큰)", "GET " + door + "\nAuthorization: Bearer (ID 토큰)", Lab.api("GET", door, next.id()), WHY);
        show("범위가 없음(관리자의 반납)", "POST " + id + "/return-requests\n" + TOKEN, Lab.api("POST", id + "/return-requests", boss.access()), WHY);
        String other = "R" + lab.bike("A", lab.person("RIDER", "A"));
        show("남의 대여", "GET " + door + "/" + other + "\n" + TOKEN, Lab.api("GET", door + "/" + other, next.access()));
        show("없는 대여", "GET " + door + "/R-none\n" + TOKEN, Lab.api("GET", door + "/R-none", next.access()));
        show("까닭 없는 위임", "POST /delegations\n" + TOKEN + "\n{\"region\":\"A\",\"purpose\":\"\",\"minutes\":10}", Lab.api("POST", "/delegations", forge("op1", "at+jwt", Contract.API, "rental.inspect"), "{\"region\":\"A\",\"purpose\":\"\",\"minutes\":10}"));
        show("오래된 로그인으로 승인", "POST /delegations/(번호)/approve\n" + TOKEN, Lab.api("POST", "/delegations/none/approve", forge("op1", "at+jwt", Contract.API, "rental.inspect", 600)), WHY);

        show("끊었다는 알림의 문에 액세스 토큰을 보냄", "POST /internal/events\n(액세스 토큰)", event(next.access()));
        show("다른 서비스 앞으로 온 알림을 보냄", "POST /internal/events\n(aud가 화면 서버인 알림)", event(forge("auth", Contract.EVENT_TYPE, Contract.WEB, "")));
        stream(lab);
        // 다시 쓴 갱신 토큰은 그 로그인을 닫아요. 그래서 맨 마지막에 해요
        show("이미 쓴 갱신 토큰을 한 번 더", "POST /oauth2/token\ngrant_type=refresh_token&client_id=ride-mobile\n&refresh_token=(이미 쓴 갱신 토큰)", refresh(t));
        show("그 뒤에는 새 갱신 토큰도", "POST /oauth2/token\ngrant_type=refresh_token&client_id=ride-mobile\n&refresh_token=(새 갱신 토큰)", refresh(next));
    }
    private static Got event(String token) throws Exception { return send(PLAIN, "POST", API + "/internal/events", token, "Content-Type", "application/secevent+jwt"); }
    /** 이어진 연결에 온 줄을 그대로 모아요. */
    private static void stream(Lab lab) throws Exception {
        String who = lab.person("RIDER", "A"); var b = new Browser(); var t = tokens(lab.code(b, who, "전화").exchange());
        var seen = Collections.synchronizedList(new ArrayList<String>());
        var line = Thread.startVirtualThread(() -> { try { PLAIN.send(HttpRequest.newBuilder(java.net.URI.create(API + "/me/stream")).header("Authorization", "Bearer " + t.access()).build(), HttpResponse.BodyHandlers.ofLines()).body().filter(l -> !l.isBlank()).forEach(seen::add); seen.add("(서버가 연결을 닫음)"); } catch (Exception e) { seen.add("(끊김)"); } });
        until(3_000, () -> seen.contains(":beat")); b.mine("POST", "/me/end-all", lab.again()); line.join(5_000);
        System.out.println("\n# 이어진 연결\nGET /me/stream\n" + TOKEN + "\n→ 200"); new LinkedHashSet<>(seen).forEach(System.out::println);
    }

    // ---- 운영: 고장 난 상태에 물어요 ----
    /** docs/runbook.sql에서 이름으로 질문을 꺼내요. 첫 줄의 주석에 어느 DB인지 적혀 있어요. */
    private static void ask(Lab lab, String name, String... with) throws Exception {
        var m = Pattern.compile("-- #region " + name + "\n-- (\\w+): ([^\n]+)\n(.*?);\n-- #endregion", Pattern.DOTALL).matcher(Files.readString(Path.of("docs/runbook.sql")));
        if (!m.find()) throw new IllegalArgumentException(name);
        System.out.println("\n# " + m.group(2) + "?");
        try (var s = (m.group(1).equals("auth") ? lab.auth : lab.rental).prepareStatement(m.group(3))) {
            for (int i = 0; i < with.length; i++) s.setString(i + 1, with[i]);
            try (var r = s.executeQuery()) {
                var meta = r.getMetaData(); int n = meta.getColumnCount(); var head = new StringBuilder(); int[] w = new int[n];
                var rows = new ArrayList<String[]>();
                while (r.next()) { var row = new String[n]; for (int i = 0; i < n; i++) row[i] = word(r.getObject(i + 1)); rows.add(row); }
                for (int i = 0; i < n; i++) { w[i] = wide(meta.getColumnLabel(i + 1)); for (var row : rows) w[i] = Math.max(w[i], wide(row[i])); head.append(pad(meta.getColumnLabel(i + 1), w[i] + 2)); }
                System.out.println(head.toString().stripTrailing());
                for (var row : rows) { var out = new StringBuilder(); for (int i = 0; i < n; i++) out.append(pad(row[i], w[i] + 2)); System.out.println(out.toString().stripTrailing()); }
                if (rows.isEmpty()) System.out.println("(없음)");
            }
        }
    }
    private static int wide(String s) { int n = 0; for (char c : s.toCharArray()) n += c >= 0x1100 ? 2 : 1; return n; }
    private static String word(Object v) { return v == null ? "아직 없음" : v instanceof Boolean b ? (b ? "예" : "아니요") : v.toString(); }

    static void runbook(Lab lab) throws Exception {
        title("일부러 고장 낸 상태에 docs/runbook.sql을 물어봄");
        // 1. 한 사람만 404
        String who = lab.person("RIDER", "A"), mine = "R" + lab.bike("A", who); var t = lab.app(who, "전화");
        run(lab.rental, "UPDATE membership SET until_at = CURRENT_TIMESTAMP WHERE member = ?", who);
        System.out.println("\n[1] " + who + ": 어제까지 되던 조회가 " + Lab.api("GET", "/regions/A/rentals/" + mine, t.access()).status());
        ask(lab, "member", who);

        // 2. 반납이 안 끝남
        String slow = lab.person("RIDER", "A"), a = lab.bike("A", slow), b = lab.bike("A", slow); String st = lab.app(slow, "전화").access();
        lock("jammed"); Accept.back("/regions/A/rentals/R" + a, st); until(5_000, () -> "REVIEW".equals(lab.state("A", "R" + a)));
        lock("down"); Accept.back("/regions/A/rentals/R" + b, st); until(5_000, () -> "UNKNOWN".equals(lab.state("A", "R" + b)) && Integer.parseInt(one(lab.rental, "SELECT tries FROM lock_command WHERE rental = ?", "R" + b)) > 1);
        System.out.println("\n[2] 반납을 눌렀는데 안 끝나요"); ask(lab, "return");
        lock("ok"); until(5_000, () -> "CLOSED".equals(lab.state("A", "R" + b)));
        System.out.println("\n# 자물쇠 서비스를 되살린 뒤 저절로"); ask(lab, "return");

        // 3. 끊었는데 계속 통함
        String lost = lab.person("RIDER", "A"); var phone = lab.app(lost, "전화"); var me = new Browser(); lab.code(me, lost, "태블릿"); var ops = Accept.operator(lab);
        ops.mine("POST", "/ops/delivery/false", null); me.mine("POST", "/me/devices/" + phone.sid() + "/end", lab.again());
        System.out.println("\n[3] 전화를 끊었는데 그 토큰이 " + Lab.api("GET", "/regions/A/rentals", phone.access()).status()); ask(lab, "live", lost); ask(lab, "unsent");
        ops.mine("POST", "/ops/delivery/true", null); until(3_000, () -> Lab.api("GET", "/regions/A/rentals", phone.access()).status() == 401); until(3_000, () -> "0".equals(one(lab.auth, "SELECT COUNT(*) FROM outbox WHERE sent_at IS NULL")));
        System.out.println("\n# 알림 보내기를 되살린 뒤 그 토큰: " + Lab.api("GET", "/regions/A/rentals", phone.access()).status()); ask(lab, "unsent");

        // 4. 갱신 실패가 늘어남
        for (int i = 0; i < 3; i++) { var x = lab.app(lab.person("RIDER", "A"), "전화"); refresh(x); refresh(x); }
        System.out.println("\n[4] 자꾸 다시 로그인하래요"); ask(lab, "ended");

        // 5. 위임으로 본 기록
        var op = lab.staff(new Browser(), lab.person("OPERATOR", null)); var other = lab.staff(new Browser(), lab.person("OPERATOR", null));
        String seen = "R" + lab.bike("A", lab.person("RIDER", "A")), task = Lab.api("POST", "/delegations", op.access(), Stories.WISH).body(); Lab.api("POST", "/delegations/" + task + "/approve", other.access());
        for (int i = 0; i < 3; i++) Lab.api("GET", "/regions/A/rentals/" + seen, op.access());
        System.out.println("\n[5] 위임으로 본 기록이 많아요"); ask(lab, "looked", task);
        run(lab.rental, "UPDATE delegation SET until_at = CURRENT_TIMESTAMP WHERE id = ?", task);
        System.out.println("\n# 기한을 지금으로 바꾼 뒤 그 운영자의 조회: " + Lab.api("GET", "/regions/A/rentals/" + seen, op.access()).status());

        // 6. 키가 샘
        ops.mine("POST", "/ops/keys/replace", lab.again()); System.out.println("\n[6] 서명 키를 바꾼 뒤"); ask(lab, "keys");
    }

    // ---- 설계: 무엇을 누르면 무엇이 끝나나 ----
    /** 한 사람의 전화와 노트북. 전화의 이어진 연결과 푸시, 노트북의 화면 로그인까지 살아 있어요. */
    private record Home(String who, String bike, Stories.Device phone, Browser laptop) { }
    private interface Press { void on(Home h) throws Exception; }
    private static String left(boolean alive) { return alive ? "남음" : "끝남"; }

    static void ends(Lab lab) throws Exception {
        title("누른 지 1초 뒤에 남은 것. 그냥 다시 = 비밀번호를 안 묻고 다시 로그인됨");
        var press = new LinkedHashMap<String, Press>();
        press.put("화면나감", h -> h.laptop().bff("POST", "/bff/logout"));
        press.put("앱나감", h -> { if (send(PLAIN, "POST", AUTH + "/oauth2/revoke", form("token", h.phone().t().refresh(), "client_id", Contract.MOBILE_APP)).status() != 200) throw new IllegalStateException("거두기"); });
        press.put("기기", h -> h.phone().browser().mine("POST", "/me/devices/" + h.phone().t().sid() + "/end", lab.again()));
        press.put("모두", h -> h.phone().browser().mine("POST", "/me/end-all", lab.again()));
        press.put("비번", h -> h.phone().browser().mine("POST", "/me/password", lab.again("\"next\":\"" + random() + "\"")));
        press.put("소속", h -> run(lab.rental, "UPDATE membership SET until_at = CURRENT_TIMESTAMP WHERE member = ?", h.who()));
        press.put("연결", h -> { String sub = "ext-" + random().substring(0, 6), id = Stories.idToken(sub, "x@mail.example.test"); var b = h.phone().browser(); if (b.mine("POST", "/me/links", lab.again(id)).status() != 200 || b.mine("POST", "/me/links/end", lab.again(id)).status() != 200) throw new IllegalStateException("연결"); });
        var rows = new LinkedHashMap<String, StringBuilder>();
        for (String r : List.of("노트북의 화면 로그인", "노트북: 그냥 다시", "전화: 그냥 다시", "갱신 토큰", "액세스 토큰", "이어진 연결", "푸시 기기", "내 대여 보기")) rows.put(r, new StringBuilder(pad(r, 22)));
        System.out.println(pad("", 22) + String.join("", press.keySet().stream().map(k -> pad(k, 9)).toList()).stripTrailing());
        for (var p : press.values()) {
            String who = lab.person("RIDER", "A"), bike = lab.bike("A", who);
            var h = new Home(who, bike, Stories.Device.of(lab, who, "전화"), lab.web(who));
            p.on(h); Thread.sleep(1_000);
            var token = h.phone().t().access();
            put(rows, "노트북의 화면 로그인", left(h.laptop().get(WEB + "/bff/me").status() == 200));
            put(rows, "노트북: 그냥 다시", left(Stories.silent(h.laptop())));
            put(rows, "전화: 그냥 다시", left(Stories.silent(h.phone().browser())));
            put(rows, "액세스 토큰", left(Lab.api("GET", "/regions/A/rentals", token).status() == 200));
            put(rows, "이어진 연결", left(!h.phone().line().isDone()));
            put(rows, "푸시 기기", left(!"0".equals(one(lab.rental, "SELECT COUNT(*) FROM push_device WHERE member = ?", who))));
            put(rows, "내 대여 보기", left(Lab.api("GET", "/regions/A/rentals/R" + bike, token).status() == 200));
            put(rows, "갱신 토큰", left(refresh(h.phone().t()).status() == 200));
        }
        rows.values().forEach(r -> System.out.println(r.toString().stripTrailing()));
    }
    private static void put(Map<String, StringBuilder> rows, String row, String seen) { rows.get(row).append(pad(seen, 9)); }
}
