import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/**
 * 공통 시험 T1~T7의 자동 판정이에요. 서버 코드에는 손대지 않고, DB와 네트워크 쪽에서 순서를 붙잡아요.
 *   one      서버 프로세스 한 개     two   서버 프로세스 두 개가 DB 하나를 같이 써요
 *   matrix   올바른 구현과 틀린 구현을 모두 채점해요     http://…  이미 떠 있는 서버를 채점해요
 */
public class Judge {
    static final HttpClient http = HttpClient.newHttpClient();
    static Connection db; static Statement sql;
    static String left, right;                                       // 첫 번째 요청과 두 번째 요청을 받을 서버
    static final List<String> record = new ArrayList<>(), wrong = new ArrayList<>();

    // ---- 요청 보내기 ----
    record Reply(int status, String body) { String text() { return status == 0 ? "응답 없음: " + body : status + " " + body.replaceAll("[{}\"]", ""); }
        String approval() { return body.replaceAll(".*\"approval_id\":\"(\\w+)\".*", "$1"); } }
    static Reply post(String base, String id, String user, String key, String tenant, String bike) {
        Reply r;
        try {
            var q = HttpRequest.newBuilder(URI.create(base + "/v1/tenants/" + tenant + "/rental-approvals")).timeout(Duration.ofSeconds(4)).header("Content-Type", "application/json")
                    .header("Authorization", "Bearer demo-" + user.toLowerCase()).header("Idempotency-Key", key).header("X-Request-Id", id).POST(HttpRequest.BodyPublishers.ofString("{\"bike_id\":\"" + bike + "\"}")).build();
            var a = http.send(q, HttpResponse.BodyHandlers.ofString()); r = new Reply(a.statusCode(), a.body());
        } catch (Exception e) { r = new Reply(0, "연결이 끊김"); }
        synchronized (record) { record.add("  " + id + "  " + user + " " + key + " " + tenant + "/" + bike + " → " + r.text()); }
        return r;
    }
    static Reply get(String base, String user, String key) {
        Reply r;
        try { var a = http.send(HttpRequest.newBuilder(URI.create(base + "/v1/tenants/A/rental-approvals?key=" + key)).header("Authorization", "Bearer demo-" + user.toLowerCase()).build(), HttpResponse.BodyHandlers.ofString()); r = new Reply(a.statusCode(), a.body()); }
        catch (Exception e) { r = new Reply(0, "연결이 끊김"); }
        synchronized (record) { record.add("  조회   " + user + " " + key + " → " + r.text()); }
        return r;
    }
    static Future<Reply> later(Callable<Reply> c) { var f = new FutureTask<>(c); Thread.ofVirtual().start(f); return f; }

    // ---- DB 들여다보기 ----
    static long count(String q) throws SQLException { try (var r = sql.executeQuery(q)) { r.next(); return r.getLong(1); } }
    static String bikes() throws SQLException {
        return text("select string_agg(tenant_id || '/' || bike_id || ' ' || status || ' ' || version, ', ' order by tenant_id, bike_id) from bike");
    }
    static String text(String q) throws SQLException { try (var r = sql.executeQuery(q)) { r.next(); return r.getString(1); } }
    static String state() throws SQLException {
        return bikes() + " | 승인 " + text("select coalesce(string_agg('R' || approval_id || '(' || user_id || ', ' || bike_id || ')', ' ' order by approval_id), '없음') from rental_approval")
                + " | 멱등 기록 " + count("select count(*) from idempotency_record") + "줄";
    }
    static void must(String what, boolean ok) { if (!ok) wrong.add(what); }
    static void only(String b17, String b18) throws SQLException {
        must("자전거 상태가 다름: " + bikes(), bikes().equals("A/B17 " + b17 + ", A/B18 " + b18 + ", B/B17 AVAILABLE 7"));
    }
    static void approvals(int n) throws SQLException { long got = count("select count(*) from rental_approval where released_at is null"); must("승인이 " + got + "건", got == n); }

    // region gate
    /** 다른 연결로 B17의 줄을 먼저 잠가요.
        두 요청이 DB 안에서 모두 멈춘 것을 확인한 뒤에 풀어요 */
    static List<Reply> together(Callable<Reply> a, Callable<Reply> b) throws Exception {
        try (var holder = Pebble.connect(); var s = holder.createStatement()) {
            holder.setAutoCommit(false);
            s.execute("select 1 from bike where tenant_id = 'A' and bike_id = 'B17' for update");
            var f = later(a); waitBlocked(1);
            var g = later(b); long n = waitBlocked(2);
            record.add("  멈춘 곳  B17의 줄을 시험이 잠가 둔 동안 DB 안에서 기다린 요청 "
                    + n + "개. 그 뒤에 풀었어요");
            holder.rollback();
            return List.of(f.get(), g.get());
        }
    }
    // endregion
    // region wait
    static long waitBlocked(int want) throws Exception {
        long n = 0, end = System.nanoTime() + 900_000_000L;
        for (; System.nanoTime() < end && n < want; Thread.sleep(10)) n = count("""
                select count(*) from pg_stat_activity
                where application_name = 'pebble18' and wait_event_type = 'Lock'""");
        return n;
    }
    // endregion

    // region dropper
    /** 응답만 잃어버리는 중계기. 서버의 답이 여기까지 온 것을 확인하고, 앱에는 전하지 않은 채 연결을 끊어요 */
    static String dropper(String base, StringBuffer seen) throws IOException {
        var door = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            try (door; var app = door.accept(); var server = new Socket("127.0.0.1", URI.create(base).getPort())) {
                Thread.ofVirtual().start(() -> { try { app.getInputStream().transferTo(server.getOutputStream()); } catch (IOException e) { } });
                byte[] b = new byte[4096]; int n = server.getInputStream().read(b);
                seen.append(new String(b, 0, Math.max(n, 0)).lines().findFirst().orElse("없음"));
            } catch (IOException e) { seen.append(e); }
        });
        return "http://127.0.0.1:" + door.getLocalPort();
    }
    // endregion

    // region tests
    static void t1() throws Exception {
        var r = post(left, "req-1", "U1", "k1", "A", "B17");
        must("응답이 " + r.text(), r.status == 201 && r.body.contains("\"state\":\"HELD\"")); approvals(1); only("HELD 8", "AVAILABLE 7");
    }
    static void t2() throws Exception {
        var seen = new StringBuffer();
        post(dropper(left, seen), "req-1", "U1", "k1", "A", "B17");
        record.add("  멈춘 곳  중계기가 서버에게서 받은 것: " + seen + ". 앱에는 전하지 않고 끊었어요");
        String made = text("select 'R' || max(approval_id) from rental_approval");
        var r = post(right, "req-2", "U1", "k1", "A", "B17");
        must("다시 보냈더니 " + r.text(), r.status == 201 && r.approval().equals(made)); approvals(1); only("HELD 8", "AVAILABLE 7");
    }
    static void t3() throws Exception {
        var two = together(() -> post(left, "req-1", "U1", "k1", "A", "B17"), () -> post(right, "req-2", "U2", "k2", "A", "B17"));
        must("성공이 " + two.stream().filter(r -> r.status == 201).count() + "명", two.stream().filter(r -> r.status == 201).count() == 1);
        must("진 쪽의 답이 다름", two.stream().filter(r -> r.status == 409 && r.body.contains("BIKE_UNAVAILABLE")).count() == 1);
        approvals(1); only("HELD 8", "AVAILABLE 7"); must("진 쪽의 멱등 기록이 남음", count("select count(*) from idempotency_record where approval_id is null") == 0);
    }
    static void t4() throws Exception {
        post(left, "req-1", "U1", "k1", "A", "B17"); var r = post(right, "req-2", "U1", "k1", "A", "B18");
        must("같은 키로 B18을 요청했더니 " + r.text(), r.status == 409 && r.body.contains("KEY_REUSED")); approvals(1); only("HELD 8", "AVAILABLE 7");
    }
    static void t5() throws Exception {
        var r = post(left, "req-1", "U1", "k1", "B", "B17");
        must("응답이 " + r.text(), r.status == 403 && !r.body.contains("B17") && !r.body.contains("AVAILABLE")); approvals(0); only("AVAILABLE 7", "AVAILABLE 7");
    }
    static void t6() throws Exception {
        // 승인 기록을 넣는 순간 DB가 멈췄다가 예외를 내게 해요. 자전거 줄은 이미 바꾼 뒤예요
        sql.execute("create function broken() returns trigger language plpgsql as $$ begin perform pg_advisory_xact_lock(18); raise exception '시험용 고장'; end $$; create trigger broken before insert on rental_approval for each row execute function broken()");
        try (var holder = Pebble.connect(); var s = holder.createStatement()) {
            s.execute("select pg_advisory_lock(18)");
            var f = later(() -> post(left, "req-1", "U1", "k1", "A", "B17")); waitBlocked(1);
            record.add("  멈춘 곳  승인 기록을 넣는 순간. 이때 밖에서 본 자전거: " + bikes());
            s.execute("select pg_advisory_unlock(18)"); must("고장 났는데 성공이라고 답함", f.get().status != 201);
        }
        record.add("  고장 뒤  " + state());
        only("AVAILABLE 7", "AVAILABLE 7"); approvals(0); must("성공 결과가 남음", count("select count(*) from idempotency_record") == 0);
        sql.execute("drop trigger broken on rental_approval; drop function broken()");
        var r = post(right, "req-2", "U1", "k1", "A", "B17"); must("다시 처리했더니 " + r.text(), r.status == 201); approvals(1);
    }
    static void t7() throws Exception {
        var two = together(() -> post(left, "req-1", "U1", "k1", "A", "B17"), () -> post(right, "req-2", "U1", "k1", "A", "B17"));
        must("두 답이 다름: " + two.get(0).text() + " / " + two.get(1).text(), two.get(0).status == 201 && two.get(1).status == 201 && two.get(0).approval().equals(two.get(1).approval()));
        approvals(1); only("HELD 8", "AVAILABLE 7");
    }
    // endregion

    // region extra
    /** T1~T7에는 없지만 계약에는 있는 줄: 첫 요청이 2초 넘게 걸리면 같은 키의 두 번째 요청은 IN_PROGRESS를 받아요 */
    static void extra() throws Exception {
        sql.execute("create function slow() returns trigger language plpgsql as $$ begin perform pg_sleep(3); return new; end $$; create trigger slow before insert on rental_approval for each row execute function slow()");
        var f = later(() -> post(left, "req-1", "U1", "k1", "A", "B17")); Thread.sleep(300);
        record.add("  멈춘 곳  승인 기록을 넣기 전에 3초 동안 재웠어요");
        boolean canAsk = !left.contains(":819"); int during = canAsk ? get(right, "U1", "k1").status : 404;      // Spring 판에는 조회가 없어요
        var early = post(right, "req-2", "U1", "k1", "A", "B17"); var done = f.get();
        must("처리 중의 조회가 404가 아님", during == 404); if (canAsk) must("끝난 뒤의 조회가 200이 아님", get(right, "U1", "k1").status == 200);
        var again = post(right, "req-3", "U1", "k1", "A", "B17");
        must("2초를 넘긴 답이 " + early.text(), early.status == 409 && early.body.contains("IN_PROGRESS"));
        must("나중에 물어본 답이 다름", again.status == 201 && again.approval().equals(done.approval())); approvals(1); only("HELD 8", "AVAILABLE 7");
    }
    // endregion

    interface Test { void run() throws Exception; }
    static final Map<String, Test> TESTS = new LinkedHashMap<>();
    static { TESTS.put("T1 승인 한 건", Judge::t1); TESTS.put("T2 커밋 뒤 응답이 사라짐", Judge::t2); TESTS.put("T3 두 사람이 동시에", Judge::t3); TESTS.put("T4 같은 키, 다른 자전거", Judge::t4);
             TESTS.put("T5 남의 지역", Judge::t5); TESTS.put("T6 자전거를 바꾼 뒤 고장", Judge::t6); TESTS.put("T7 같은 요청 두 통이 겹침", Judge::t7); TESTS.put("덤 첫 요청이 3초 걸림", Judge::extra); }

    /** 시험 하나: 처음 상태로 되돌리고, 실행하고, 어긋난 조건을 모아요 */
    static List<String> judge(String name, boolean guardIndex, boolean print) throws Exception {
        sql.execute(Files.readString(Path.of("schema.sql"))); if (!guardIndex) sql.execute("drop index one_active_approval");
        record.clear(); wrong.clear(); String before = state();
        TESTS.get(name).run();
        if (print) { System.out.println("[" + name + "]\n  처음     " + before); record.forEach(System.out::println); System.out.println("  마지막   " + state() + "\n  판정     " + (wrong.isEmpty() ? "통과" : "실패: " + wrong)); }
        return List.copyOf(wrong);
    }

    static Process start(String mode, int port, String name) throws Exception {
        var b = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", System.getProperty("java.class.path"), "Pebble.java", "" + port, name).redirectErrorStream(true).redirectOutput(new File("/tmp/pebble-" + name + ".log"));
        b.environment().put("MODE", mode); return b.start();
    }
    static void waitReady(int port) throws Exception {
        for (int i = 0; i < 200; i++) try { new Socket("127.0.0.1", port).close(); return; } catch (IOException e) { Thread.sleep(50); }
        throw new IllegalStateException("서버가 뜨지 않았어요: " + port);
    }

    public static void main(String[] args) throws Exception {
        String how = args.length > 0 ? args[0] : "one";
        db = Pebble.connect(); sql = db.createStatement(); sql.execute("set client_min_messages = warning"); sql.execute(Files.readString(Path.of("schema.sql")));
        if (how.equals("matrix")) { matrix(); return; }
        var ps = new ArrayList<Process>(); int bad = 0;
        try {
            if (how.startsWith("http")) { left = how; right = args.length > 1 ? args[1] : how; System.out.println("이미 떠 있는 서버를 채점해요: " + left + ", " + right + "\n"); }
            else {
                String mode = System.getenv().getOrDefault("MODE", "right");
                for (int i = 1; i <= (how.equals("two") ? 2 : 1); i++) ps.add(start(mode, 8180 + i, "서버" + i));
                for (int i = 1; i <= ps.size(); i++) waitReady(8180 + i);
                left = "http://127.0.0.1:8181"; right = "http://127.0.0.1:" + (8180 + ps.size());
                System.out.println("서버 프로세스 " + ps.size() + "개, DB 하나. 첫 요청은 " + left.substring(17) + "번, 다음 요청은 " + right.substring(17) + "번 포트로 보내요\n");
            }
            for (String t : TESTS.keySet()) bad += judge(t, true, true).isEmpty() ? 0 : 1;
        } finally { ps.forEach(Process::destroy); }
        for (int i = 1; i <= ps.size(); i++) {
            var log = Files.readAllLines(Path.of("/tmp/pebble-서버" + i + ".log"));
            System.out.println((i == 1 ? "\n[서버 기록]\n" : "") + log.get(0) + ", 처리한 요청 " + log.stream().filter(l -> l.contains(" req-")).count() + "개");
        }
        System.out.println("\n결과: " + TESTS.size() + "개 중 " + (TESTS.size() - bad) + "개 통과");
        System.exit(bad == 0 ? 0 : 1);
    }

    static void matrix() throws Exception {
        String[][] all = { {"right", "올바른 구현"}, {"two-tables", "표를 하나 줄인 구현"}, {"read-then-write", "읽고 나서 쓰기"}, {"jvm-lock", "읽고 쓰기 + 자바 락"}, {"no-key", "멱등 기록 없음"}, {"two-commits", "커밋을 둘로 나눔"} };
        System.out.println("○ 통과  × 실패  (읽고 나서 쓰는 두 구현은 DB의 유일 색인을 뺀 상태로 채점해요)\n\n서버  구현                   T1 T2 T3 T4 T5 T6 T7");
        var why = new ArrayList<String>();
        for (var m : all) {
            Process a = start(m[0], 8181, "서버1"), b = start(m[0], 8182, "서버2");
            try {
                waitReady(8181); waitReady(8182);
                for (int servers = 1; servers <= 2; servers++) {
                    left = "http://127.0.0.1:8181"; right = "http://127.0.0.1:" + (8180 + servers);
                    var line = new StringBuilder();
                    for (String t : TESTS.keySet()) if (t.startsWith("T")) {
                        var w = judge(t, !m[0].matches("read-then-write|jvm-lock"), false); line.append(w.isEmpty() ? "○  " : "×  ");
                        if (!w.isEmpty()) why.add("  서버 " + servers + "개, " + m[1] + ", " + t.substring(0, 2) + ": " + String.join(" / ", w));
                    }
                    System.out.println(servers + "개   " + m[1] + " ".repeat(Math.max(1, 23 - m[1].chars().map(c -> c > 0x1100 ? 2 : 1).sum())) + line);
                }
            } finally { a.destroy(); b.destroy(); a.waitFor(); b.waitFor(); }
        }
        System.out.println("\n왜 실패했나"); why.forEach(System.out::println);
        System.exit(0);
    }
}
