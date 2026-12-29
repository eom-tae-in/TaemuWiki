import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 23장·30장 실습: 같은 자전거를 두 명이 동시에 요청하면?
 *
 *   ./lab.sh java-lib                                  드라이버 내려받기(한 번만)
 *   ./lab.sh java ApprovalLab mysql show T3 T7         시험을 실행하고 두 세션의 시간표를 보여 줘요
 *   ./lab.sh java ApprovalLab pg    test               T1~T7과 추가 시험을 모두 판정해요
 *   ./lab.sh java ApprovalLab mysql mutants            일부러 틀리게 만든 구현을 시험이 잡아내는지 봐요
 *   ./lab.sh java ApprovalLab mysql views              응답만 볼 때와 기록만 볼 때 무엇을 놓치는지 봐요
 *   ./lab.sh java ApprovalLab mysql traces             틀린 구현이 남긴 응답과 기록을 나란히 봐요
 *   ./lab.sh java ApprovalLab mysql constraints        유니크 제약을 하나씩 빼고 시험해요 (끝나면 되돌려요)
 *   ./lab.sh java ApprovalLab mysql limit              다른 사람이 계속 끼어들 때 재시도를 멈추는지 봐요
 *   ./lab.sh java ApprovalLab mysql luck 200           겹침을 우연에 맡기면 몇 번이나 들키는지 세요
 *   ./lab.sh java ApprovalLab mysql repeat 200         올바른 구현을 여러 번 겹쳐 봐요
 *   ./lab.sh java ApprovalLab mysql crash              서버 프로세스를 정말 죽이고 무엇이 남는지 봐요
 *   (끝에 --save를 붙이면 results/에 저장)
 *
 * 승인 DB(dbbike)만 써요. 시험마다 자전거 세 대와 빈 승인 기록으로 되돌리고 시작해요.
 */
public class ApprovalLab {

    // ------------------------------------------------------------------ 주고받는 것

    /** requestId는 네트워크 시도마다 새로, idemKey는 같은 업무를 다시 보낼 때 그대로 */
    record Request(String requestId, String tenantId, String riderId, String idemKey, String bikeId) {}

    /** 서버의 최종 응답. replayed는 처음 성공을 다시 돌려준 것인지 알려 주는 기록용 표시예요 */
    record Response(int status, String code, String approvalId, String bikeId, Integer heldVersion, boolean replayed) {
        static Response ok(Approval a, boolean replayed) { return new Response(201, "HELD", a.approvalId, a.bikeId, a.heldVersion, replayed); }
        static Response fail(int status, String code) { return new Response(status, code, null, null, null, false); }
        @Override public String toString() {
            return approvalId == null ? status + " " + code : "%d %s %s %s·%d%s".formatted(status, code, approvalId, bikeId, heldVersion, replayed ? " (다시 돌려줌)" : "");
        }
    }
    record Bike(String state, int version) { @Override public String toString() { return state + "·" + version; } }
    record Approval(String approvalId, String bikeId, int heldVersion) {}

    // ------------------------------------------------------------------ 승인 서비스

    // #region service
    static class ApprovalService {
        static final int MAX_ATTEMPTS = 3;
        final Map<String, Set<String>> allowedTenants =
                Map.of("U1", Set.of("A"), "U2", Set.of("A"));

        Response approve(Request r) throws Exception {
            // 권한은 DB에 가기 전에. 요청에 적힌 지역을 믿지 않아요
            if (!allowed(r)) return Response.fail(403, "FORBIDDEN");
            for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
                try (Connection con = open()) {
                    con.setAutoCommit(false);
                    try {
                        Response answer = tryOnce(con, r, attempt);
                        // null이면 새 트랜잭션에서 다시 판단해요
                        if (answer != null) return answer;
                    } catch (SQLException e) {
                        log("DB 오류 " + e.getSQLState() + " → 되돌리고 다시 판단");
                        rollbackQuietly(con);
                        if (!worthAnotherLook(e)) throw e;
                    } catch (RuntimeException e) {
                        rollbackQuietly(con);
                        throw e;
                    }
                }
                Thread.sleep(ThreadLocalRandom.current().nextInt(5, 20) * attempt);
            }
            return Response.fail(503, "TRY_AGAIN");   // 한도를 넘으면 알려요
        }

        /** 트랜잭션 하나. 답이 정해지면 응답을, 남이 먼저 바꿨으면 null을 줘요 */
        Response tryOnce(Connection con, Request r, int attempt) throws Exception {
            // 자전거를 먼저 읽고, 그다음에 키를 찾아요 (까닭은 23.8절)
            Bike bike = findBike(con, r);
            at(Point.BETWEEN_READS, attempt);
            Approval first = findByKey(con, r);
            if (first != null) {                 // 이 키로 이미 성공했어요
                con.rollback();
                return first.bikeId.equals(r.bikeId)
                        ? Response.ok(first, true)
                        : Response.fail(409, "KEY_REUSED");
            }
            if (bike == null) {
                con.rollback();
                return Response.fail(404, "BIKE_NOT_FOUND");
            }
            if (!bike.state.equals("AVAILABLE")) {
                con.rollback();
                return Response.fail(409, "BIKE_UNAVAILABLE");
            }

            // 내가 본 그대로일 때만 확보해요
            at(Point.BEFORE_HOLD, attempt);
            if (hold(con, r, bike.version) == 0) {   // 읽은 뒤에 누가 바꿨어요
                con.rollback();
                return null;   // 남인지, 내 중복인지는 새로 읽어야 알아요
            }
            at(Point.AFTER_HOLD, attempt);

            // 승인 기록이 곧 같은 요청에 돌려줄 결과예요. 같은 트랜잭션에 넣어요
            Approval made = new Approval(newApprovalId(), r.bikeId, bike.version + 1);
            record(con, r, made);
            con.commit();
            log("COMMIT");
            at(Point.AFTER_COMMIT, attempt);
            return Response.ok(made, false);
        }

        boolean allowed(Request r) {
            return allowedTenants.getOrDefault(r.riderId, Set.of())
                    .contains(r.tenantId);
        }

        Bike findBike(Connection con, Request r) throws SQLException {
            return one(con, "SELECT bike_state, version_no FROM bike "
                    + "WHERE tenant_id = ? AND bike_id = ?",
                    rs -> new Bike(rs.getString(1), rs.getInt(2)),
                    "자전거 조회", r.tenantId, r.bikeId);
        }
        Approval findByKey(Connection con, Request r) throws SQLException {
            return one(con, """
                    SELECT approval_id, bike_id, held_version FROM approval
                    WHERE tenant_id = ? AND rider_id = ?
                      AND operation_name = 'APPROVE' AND idem_key = ?""",
                    rs -> new Approval(rs.getString(1), rs.getString(2),
                            rs.getInt(3)),
                    "키 조회", r.tenantId, r.riderId, r.idemKey);
        }
        int hold(Connection con, Request r, int seenVersion) throws SQLException {
            return update(con, """
                    UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
                    WHERE tenant_id = ? AND bike_id = ?
                      AND bike_state = 'AVAILABLE' AND version_no = ?""",
                    "확보 UPDATE", r.tenantId, r.bikeId, seenVersion);
        }
        void record(Connection con, Request r, Approval a) throws SQLException {
            update(con, """
                    INSERT INTO approval
                        (tenant_id, approval_id, rider_id, operation_name,
                         idem_key, bike_id, held_version)
                    VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)""",
                    "승인 INSERT", r.tenantId, a.approvalId, r.riderId,
                    r.idemKey, a.bikeId, a.heldVersion);
        }

        /** 처음부터 다시 하면 답이 정해질 수 있는 오류인가요? */
        boolean worthAnotherLook(SQLException e) {
            String state = String.valueOf(e.getSQLState());
            int code = e.getErrorCode();
            return state.equals("23505") || code == 1062   // 유니크 위반
                || state.equals("40001")                   // 직렬화 실패
                || state.equals("40P01")                   // 교착
                || state.equals("55P03") || code == 1205   // 잠금 시간 초과
                || state.startsWith("08");   // 연결 끊김: 키로 확인해야 알아요
        }
    }
    // #endregion

    static String newApprovalId() { return "AP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(); }

    // ------------------------------------------------------------------ 멈춤 지점과 시간표

    /** 경쟁을 우연에 맡기지 않으려고, 정해 둔 지점에서 시험이 끼어들 수 있게 해요 */
    enum Point { BETWEEN_READS, BEFORE_HOLD, AFTER_HOLD, AFTER_RECORD, AFTER_COMMIT }
    interface Hook { void at(String who, Point p, int attempt) throws Exception; }
    static volatile Hook hook = (w, p, n) -> {};
    static void at(Point p, int attempt) throws Exception { hook.at(who.get(), p, attempt); }

    static final ThreadLocal<String> who = ThreadLocal.withInitial(() -> "-");
    record Event(double ms, String who, String text) {}
    static final List<Event> events = Collections.synchronizedList(new ArrayList<>());
    static volatile long t0;
    static void log(String text) { events.add(new Event((System.nanoTime() - t0) / 1e6, who.get(), text)); }

    interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }
    static <T> T one(Connection con, String sql, RowMapper<T> m, String label, Object... args) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            try (ResultSet rs = ps.executeQuery()) {
                T v = rs.next() ? m.map(rs) : null;
                log(label + " → " + (v == null ? "없음" : v instanceof Approval a ? a.approvalId : v.toString()));
                return v;
            }
        }
    }
    static int update(Connection con, String sql, String label, Object... args) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            long s = System.nanoTime();
            log(label + " 보냄");
            int n = ps.executeUpdate();
            double ms = (System.nanoTime() - s) / 1e6;
            log(label + " → " + n + "행" + (ms > 20 ? " (%.0f ms 만에)".formatted(ms) : ""));
            if (label.equals("승인 INSERT")) afterRecord();
            return n;
        }
    }
    static void afterRecord() {
        try { at(Point.AFTER_RECORD, 1); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    static void rollbackQuietly(Connection con) { try { con.rollback(); } catch (SQLException ignored) {} }

    // ------------------------------------------------------------------ 시험

    /** 무엇을 보고 판정했나요: 손님이 받은 응답, DB에 남은 기록, 둘을 맞댄 것 */
    enum Seen { ANSWER, STORED, BOTH }
    record Check(Seen seen, String what, boolean ok) {}
    static Check answer(String what, boolean ok) { return new Check(Seen.ANSWER, what, ok); }
    static Check stored(String what, boolean ok) { return new Check(Seen.STORED, what, ok); }
    static Check both(String what, boolean ok) { return new Check(Seen.BOTH, what, ok); }
    interface Case { List<Check> run(ApprovalService s) throws Exception; }
    static final Map<String, String> TITLES = new LinkedHashMap<>();
    static final Map<String, Case> CASES = new LinkedHashMap<>();
    static void define(String id, String title, Case c) { TITLES.put(id, title); CASES.put(id, c); }

    static Request req(String rider, String key, String bike) { return req("A", rider, key, bike); }
    static Request req(String tenant, String rider, String key, String bike) {
        return new Request("REQ-" + UUID.randomUUID().toString().substring(0, 6), tenant, rider, key, bike);
    }
    /** 이름표를 붙여 요청 하나를 보내요. 앱 예외는 500으로 바꿔요 */
    static Response send(ApprovalService s, String label, Request r) {
        who.set(label);
        Response a;
        try { a = s.approve(r); }
        catch (LostResponse e) { log("응답이 오는 길에 끊김"); return null; }
        catch (Exception e) { log("앱 예외: " + e.getMessage()); a = Response.fail(500, "ERROR"); }
        log("응답 " + a);
        return a;
    }
    static class LostResponse extends RuntimeException {}

    /** 두 요청을 겹쳐요. 둘 다 '빌릴 수 있음'을 읽은 뒤에 출발시키고, 먼저 확보한 쪽은 상대가 잠금을 기다릴 때까지 커밋을 미뤄요 */
    // #region race
    static List<Response> race(ApprovalService s, Request ra, Request rb)
            throws Exception {
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        hook = (label, point, attempt) -> {
            if (attempt > 1) return;
            if (point == Point.BEFORE_HOLD)
                bothHaveRead.await(3, TimeUnit.SECONDS);
            if (point == Point.AFTER_HOLD) waitUntilSomeoneIsBlocked();
        };
        try (ExecutorService two = Executors.newFixedThreadPool(2)) {
            Future<Response> a = two.submit(() -> send(s, "A", ra));
            Future<Response> b = two.submit(() -> send(s, "B", rb));
            return List.of(a.get(), b.get());
        } finally { hook = (w, p, n) -> {}; }
    }
    // #endregion

    static void defineCases() {
        define("T1", "처음 승인", s -> {
            Response a = send(s, "U1", req("U1", "k1", "B17"));
            return List.of(answer("201", a.status == 201), stored("승인 1건", approvals("A") == 1),
                    stored("A/B17만 HELD·8", bikes().equals("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7")));
        });
        define("T2", "커밋 직후 응답 유실, 같은 요청 재전송", s -> {
            hook = (w, p, n) -> { if (p == Point.AFTER_COMMIT) throw new LostResponse(); };
            Response lost = send(s, "U1", req("U1", "k1", "B17"));
            hook = (w, p, n) -> {};
            String first = scalar("SELECT approval_id FROM approval WHERE tenant_id = 'A'");
            Response again = send(s, "U1", req("U1", "k1", "B17"));
            return List.of(answer("첫 응답은 못 받음", lost == null), answer("재전송도 201", again.status == 201), both("최초 승인 ID", first.equals(again.approvalId)),
                    stored("총 1건·버전 8", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
        define("T3", "두 사람이 같은 자전거를 경쟁", s -> {
            List<Response> r = race(s, req("U1", "k1", "B17"), req("U2", "k2", "B17"));
            return List.of(answer("한 명만 201", r.stream().filter(x -> x.status == 201).count() == 1),
                    answer("다른 한 명은 409 BIKE_UNAVAILABLE", r.stream().filter(x -> x.code.equals("BIKE_UNAVAILABLE")).count() == 1),
                    stored("승인 1건·버전 8", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
        define("T4", "같은 키로 다른 자전거", s -> {
            send(s, "U1", req("U1", "k1", "B17"));
            Response r = send(s, "U1", req("U1", "k1", "B18"));
            return List.of(answer("409 KEY_REUSED", r.code.equals("KEY_REUSED")), stored("B18은 AVAILABLE·7", bike("A", "B18").equals("AVAILABLE·7")),
                    stored("승인 1건", approvals("A") == 1));
        });
        define("T5", "권한 없는 지역", s -> {
            Response r = send(s, "U1", req("B", "U1", "k1", "B17"));
            return List.of(answer("403", r.status == 403), answer("응답에 다른 지역 정보 없음", r.approvalId == null && r.bikeId == null && r.heldVersion == null),
                    stored("B 지역은 그대로", bike("B", "B17").equals("AVAILABLE·7") && approvals("B") == 0));
        });
        define("T6", "확보한 뒤 기록 전에 앱 예외, 이후 재시도", s -> {
            hook = (w, p, n) -> { if (p == Point.AFTER_HOLD) throw new IllegalStateException("승인 기록 직전에 죽음"); };
            Response r = send(s, "U1", req("U1", "k1", "B17"));
            hook = (w, p, n) -> {};
            boolean restored = bike("A", "B17").equals("AVAILABLE·7") && approvals("A") == 0;
            log("사이 확인 → A/B17=" + bike("A", "B17") + ", 승인 " + approvals("A") + "건");
            Response again = send(s, "U1", req("U1", "k1", "B17"));
            return List.of(answer("첫 시도는 500", r.status == 500), stored("직후에 원래 상태·승인 0건", restored),
                    answer("재시도는 201", again.status == 201), stored("재시도 후 1건·버전 8", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
        define("T7", "한 사람의 같은 요청 두 건이 겹침", s -> {
            List<Response> r = race(s, req("U1", "k1", "B17"), req("U1", "k1", "B17"));
            return List.of(answer("둘 다 201", r.stream().allMatch(x -> x.status == 201)),
                    answer("같은 승인 ID", r.stream().map(Response::approvalId).filter(Objects::nonNull).distinct().count() == 1 && r.stream().allMatch(x -> x.approvalId != null)),
                    stored("승인 1건·상태 전이 1회", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
        define("X1", "반납 뒤: 다른 사람의 새 승인과 옛 키 재전송", s -> {
            Response first = send(s, "U1", req("U1", "k1", "B17"));
            boolean returned = giveBack("A", "B17", 8);
            Response next = send(s, "U2", req("U2", "k5", "B17"));
            Response old = send(s, "U1", req("U1", "k1", "B17"));
            return List.of(stored("반납됨", returned), answer("U2의 새 승인은 버전 10", next.status == 201 && Integer.valueOf(10).equals(next.heldVersion)),
                    answer("옛 키는 최초 결과(버전 8)", old.status == 201 && Objects.equals(first.approvalId, old.approvalId) && Integer.valueOf(8).equals(old.heldVersion)),
                    stored("옛 키가 상태를 안 바꿈", bike("A", "B17").equals("HELD·10") && approvals("A") == 2));
        });
        define("X2", "같은 키로 서로 다른 자전거 두 건이 겹침", s -> {
            List<Response> r = raceKeys(s, req("U1", "k1", "B17"), req("U1", "k1", "B18"));
            return List.of(answer("하나는 201, 하나는 KEY_REUSED", r.stream().filter(x -> x.status == 201).count() == 1 && r.stream().filter(x -> x.code.equals("KEY_REUSED")).count() == 1),
                    stored("승인 1건, HELD 1대", approvals("A") == 1 && count("SELECT COUNT(*) FROM bike WHERE tenant_id = 'A' AND bike_state = 'HELD'") == 1));
        });
        define("X3", "커밋은 됐는데 서버와 DB 사이가 끊김", s -> {
            hook = (w, p, n) -> { if (p == Point.AFTER_COMMIT && n == 1) throw new SQLException("COMMIT의 답을 못 받음", "08007"); };
            Response r = send(s, "U1", req("U1", "k1", "B17"));
            hook = (w, p, n) -> {};
            return List.of(answer("201", r.status == 201), both("저장된 승인 ID", scalar("SELECT approval_id FROM approval WHERE tenant_id = 'A'").equals(r.approvalId)),
                    stored("승인 1건·버전 8", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
        define("X4", "두 조회 사이에 같은 요청이 먼저 끝남", s -> {
            boolean[] once = {false};
            hook = (w, p, n) -> {
                if (p != Point.BETWEEN_READS || once[0]) return;
                once[0] = true;
                Thread t = new Thread(() -> send(s, "B", req("U1", "k1", "B17")));
                t.start(); t.join();
            };
            Response r = send(s, "A", req("U1", "k1", "B17"));
            hook = (w, p, n) -> {};
            return List.of(answer("201", r.status == 201), both("먼저 끝난 것과 같은 승인 ID", scalar("SELECT approval_id FROM approval WHERE tenant_id = 'A'").equals(r.approvalId)),
                    stored("승인 1건·버전 8", approvals("A") == 1 && bike("A", "B17").equals("HELD·8")));
        });
    }

    /** 자전거가 달라 줄 잠금에서는 안 만나고, 유니크 키에서 만나는 경쟁 */
    static List<Response> raceKeys(ApprovalService s, Request ra, Request rb) throws Exception {
        CyclicBarrier bothHeld = new CyclicBarrier(2);
        hook = (label, point, attempt) -> { if (attempt == 1 && point == Point.AFTER_HOLD) bothHeld.await(3, TimeUnit.SECONDS); };
        try (ExecutorService two = Executors.newFixedThreadPool(2)) {
            Future<Response> a = two.submit(() -> send(s, "A", ra)), b = two.submit(() -> send(s, "B", rb));
            return List.of(a.get(), b.get());
        } finally { hook = (w, p, n) -> {}; }
    }

    // ------------------------------------------------------------------ 일부러 틀리게 만든 구현 (30장)

    // #region mutants
    static Map<String, ApprovalService> mutants() {
        Map<String, ApprovalService> m = new LinkedHashMap<>();
        m.put("조건 없이 UPDATE", new ApprovalService() {
            @Override int hold(Connection con, Request r, int seen) throws SQLException {
                return update(con, "UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = ? AND bike_id = ?",
                        "확보 UPDATE", r.tenantId, r.bikeId);
            }
            @Override void record(Connection con, Request r, Approval a) throws SQLException {
                int now = one(con, "SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?", rs -> rs.getInt(1), "버전 조회", r.tenantId, r.bikeId);
                super.record(con, r, new Approval(a.approvalId, a.bikeId, now));
            }
        });
        m.put("0행이면 바로 품절", new ApprovalService() {
            @Override Response tryOnce(Connection con, Request r, int attempt) throws Exception {
                Response x = super.tryOnce(con, r, attempt);
                return x == null ? Response.fail(409, "BIKE_UNAVAILABLE") : x;
            }
        });
        m.put("멱등 키를 안 찾음", new ApprovalService() {
            @Override Approval findByKey(Connection con, Request r) { return null; }
        });
        m.put("키가 같으면 자전거는 안 봄", new ApprovalService() {
            @Override Approval findByKey(Connection con, Request r) throws SQLException {
                Approval a = super.findByKey(con, r);
                return a == null ? null : new Approval(a.approvalId, r.bikeId, a.heldVersion);
            }
        });
        m.put("트랜잭션으로 안 묶음", new ApprovalService() {
            @Override Response tryOnce(Connection con, Request r, int attempt) throws Exception {
                con.setAutoCommit(true);
                Bike bike = findBike(con, r);
                Approval first = findByKey(con, r);
                if (first != null) return first.bikeId.equals(r.bikeId) ? Response.ok(first, true) : Response.fail(409, "KEY_REUSED");
                if (!bike.state.equals("AVAILABLE")) return Response.fail(409, "BIKE_UNAVAILABLE");
                at(Point.BEFORE_HOLD, attempt);
                if (hold(con, r, bike.version) == 0) return null;
                at(Point.AFTER_HOLD, attempt);
                Approval a = new Approval(newApprovalId(), r.bikeId, bike.version + 1);
                record(con, r, a);
                at(Point.AFTER_COMMIT, attempt);
                return Response.ok(a, false);
            }
        });
        m.put("요청에 적힌 지역을 믿음", new ApprovalService() {
            @Override boolean allowed(Request r) { return true; }
        });
        m.put("재전송에 지금 버전을 돌려줌", new ApprovalService() {
            @Override Approval findByKey(Connection con, Request r) throws SQLException {
                Approval a = super.findByKey(con, r);
                if (a == null) return null;
                int now = one(con, "SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?", rs -> rs.getInt(1), "버전 조회", r.tenantId, a.bikeId);
                return new Approval(a.approvalId, a.bikeId, now);
            }
        });
        m.put("키를 먼저, 자전거를 나중에 읽음", new ApprovalService() {
            Approval early;
            @Override Bike findBike(Connection con, Request r) throws SQLException {
                early = super.findByKey(con, r);
                try { at(Point.BETWEEN_READS, 1); } catch (Exception e) { throw new SQLException(e); }
                return super.findBike(con, r);
            }
            @Override Approval findByKey(Connection con, Request r) { return early; }
        });
        return m;
    }
    // #endregion

    // ------------------------------------------------------------------ 데이터베이스 도우미

    static boolean mysql;
    static Connection open() throws SQLException {
        Connection c = mysql ? DriverManager.getConnection("jdbc:mysql://127.0.0.1:13306/dbbike", "root", "lab")
                             : DriverManager.getConnection("jdbc:postgresql://127.0.0.1:15432/dbbike", "postgres", "lab");
        try (Statement s = c.createStatement()) { s.execute(mysql ? "SET SESSION innodb_lock_wait_timeout = 3" : "SET lock_timeout = '3s'"); }
        return c;
    }
    static String scalar(String sql) {
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) { return rs.next() ? rs.getString(1) : ""; }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }
    static int count(String sql) { return Integer.parseInt(scalar(sql)); }
    static int approvals(String tenant) { return count("SELECT COUNT(*) FROM approval WHERE tenant_id = '" + tenant + "'"); }
    static String bike(String tenant, String id) {
        return scalar("SELECT CONCAT(bike_state, '·', version_no) FROM bike WHERE tenant_id = '" + tenant + "' AND bike_id = '" + id + "'");
    }
    static String bikes() {
        return List.of("A/B17", "A/B18", "B/B17").stream().map(k -> k + "=" + bike(k.substring(0, 1), k.substring(2))).collect(Collectors.joining(" "));
    }
    /** 반납: 이 승인으로 확보한 그 상태일 때만 되돌려요 */
    static boolean giveBack(String tenant, String bikeId, int heldVersion) throws SQLException {
        who.set("반납");
        try (Connection c = open()) {
            return update(c, """
                    UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1
                    WHERE tenant_id = ? AND bike_id = ? AND bike_state = 'HELD' AND version_no = ?""", "반납 UPDATE", tenant, bikeId, heldVersion) == 1;
        }
    }
    static void reset() throws SQLException {
        try (Connection c = open(); Statement s = c.createStatement()) {
            s.executeUpdate("DELETE FROM approval");
            s.executeUpdate("UPDATE bike SET bike_state = 'AVAILABLE', version_no = 7");
        }
    }
    /** 시간을 재며 자는 대신, 잠금을 기다리는 연결이 생겼는지 DB에 물어요 */
    static void waitUntilSomeoneIsBlocked() throws Exception {
        String sql = mysql ? "SELECT COUNT(*) FROM information_schema.innodb_trx WHERE trx_state = 'LOCK WAIT'"
                           : "SELECT COUNT(*) FROM pg_stat_activity WHERE datname = 'dbbike' AND cardinality(pg_blocking_pids(pid)) > 0";
        long until = System.nanoTime() + 1_500_000_000L;
        try (Connection c = open(); Statement s = c.createStatement()) {
            while (System.nanoTime() < until) {
                try (ResultSet rs = s.executeQuery(sql)) { rs.next(); if (rs.getInt(1) > 0) { log("(상대가 잠금을 기다리는 것을 확인)"); return; } }
                Thread.sleep(120);
            }
        }
        log("(1.5초 안에 기다리는 상대가 없었음)");
    }

    // ------------------------------------------------------------------ 실행

    static final StringBuilder out = new StringBuilder();
    static void print(String s) { System.out.println(s); out.append(s).append('\n'); }
    static String pad(String s, int n) {
        int w = s.codePoints().map(c -> c >= 0x1100 && c <= 0xFFDC && c != 0x2014 ? 2 : 1).sum();
        return s + " ".repeat(Math.max(0, n - w));
    }

    static List<Check> play(String id, ApprovalService s) throws Exception {
        reset(); events.clear(); t0 = System.nanoTime(); hook = (w, p, n) -> {};
        try { return CASES.get(id).run(s); }
        catch (Exception e) { return List.of(answer("시험 도중 예외: " + e, false)); }
        finally { hook = (w, p, n) -> {}; }
    }

    public static void main(String[] args) throws Exception {
        List<String> a = new ArrayList<>(List.of(args));
        boolean save = a.remove("--save");
        if (a.size() < 2 || !Set.of("mysql", "pg").contains(a.get(0))) {
            System.out.println("쓰는 법: ./lab.sh java ApprovalLab mysql|pg  show T1 T3 … | test | mutants | views | traces | constraints | limit | luck 200 | repeat 200 | crash  [--save]");
            return;
        }
        mysql = a.get(0).equals("mysql");
        defineCases();
        try (Connection c = open()) { print((mysql ? "MySQL " : "PostgreSQL ") + c.getMetaData().getDatabaseProductVersion().split(" ")[0]); }
        switch (a.get(1)) {
            case "show" -> { for (String id : a.subList(2, a.size())) show(id); }
            case "test" -> test();
            case "mutants" -> mutantTable();
            case "views" -> views();
            case "traces" -> traces();
            case "limit" -> limit();
            case "constraints" -> constraints();
            case "luck" -> luck(Integer.parseInt(a.get(2)));
            case "repeat" -> repeat(Integer.parseInt(a.get(2)));
            case "crash" -> crash(a.get(0));
            case "die" -> { die(Point.valueOf(a.get(2)), a.get(3)); return; }
            default -> System.out.println("모르는 명령이에요: " + a.get(1));
        }
        reset();
        if (save) {
            String tag = a.get(1) + (a.get(1).equals("show") ? "_" + String.join("_", a.subList(2, a.size())) : "");
            Files.writeString(Path.of("results", "approval_" + tag + "." + a.get(0) + ".txt"), out);
        }
    }

    static void show(String id) throws Exception {
        List<Check> r = play(id, new ApprovalService());
        print("\n" + id + ". " + TITLES.get(id));
        List<Event> ev = new ArrayList<>(events);
        ev.sort(Comparator.comparingDouble(Event::ms));
        List<String> names = ev.stream().map(Event::who).distinct().sorted().toList();
        boolean two = names.equals(List.of("A", "B"));
        print("  " + pad("시각(ms)", 10) + (two ? pad("세션 A", 46) + "세션 B" : pad("누가", 8) + "한 일"));
        for (Event e : ev)
            print(("  " + pad("%.0f".formatted(e.ms), 10) + (two ? (e.who.equals("A") ? e.text : pad("", 46) + e.text) : pad(e.who, 8) + e.text)).stripTrailing());
        print("  사후 확인: " + bikes() + ", A 지역 승인 " + approvals("A") + "건");
        for (Check c : r) print("  " + (c.ok ? "통과  " : "실패  ") + c.what);
    }

    static void test() throws Exception {
        for (String id : CASES.keySet()) {
            List<Check> r = play(id, new ApprovalService());
            boolean ok = r.stream().allMatch(Check::ok);
            print((ok ? "통과  " : "실패  ") + pad(id, 4) + pad(TITLES.get(id), 48) + r.stream().filter(c -> !ok ? !c.ok : true).map(Check::what).collect(Collectors.joining(" / ")));
        }
    }

    static void mutantTable() throws Exception {
        StringBuilder head = new StringBuilder(pad("구현", 34));
        for (String id : CASES.keySet()) head.append(pad(id, 6));
        print(head.toString().stripTrailing());
        Map<String, ApprovalService> all = new LinkedHashMap<>();
        all.put("올바른 구현", new ApprovalService());
        all.putAll(mutants());
        for (var e : all.entrySet()) {
            StringBuilder line = new StringBuilder(pad(e.getKey(), 34));
            for (String id : CASES.keySet()) line.append(pad(play(id, e.getValue()).stream().allMatch(Check::ok) ? "." : "실패", 6));
            print(line.toString().stripTrailing());
        }
    }

    // ------------------------------------------------------------------ 시험을 시험해요 (30장)

    /** 데이터만 보고 규칙이 깨졌는지 묻는 사후 쿼리. 운영에서도 그대로 쓸 수 있어요 */
    // #region audit
    static final String HELD_WITHOUT_APPROVAL = """
            SELECT COUNT(*) FROM bike b
            WHERE b.bike_state = 'HELD' AND NOT EXISTS (
                SELECT 1 FROM approval a
                WHERE a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
                  AND a.held_version = b.version_no)""";
    static final String COUNT_MISMATCH = """
            SELECT COUNT(*) FROM (
                SELECT b.version_no - 7 AS moved, COUNT(a.approval_id) AS n,
                       CASE WHEN b.bike_state = 'HELD' THEN 1 ELSE 0 END AS held
                FROM bike b LEFT JOIN approval a
                  ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
                GROUP BY b.tenant_id, b.bike_id, b.version_no, b.bike_state) x
            WHERE moved <> 2 * n - held""";
    // #endregion

    /** 틀린 구현마다, 응답만 볼 때 · 기록만 볼 때 · 사후 쿼리를 돌릴 때 들키는지 */
    static void views() throws Exception {
        print(pad("틀린 구현", 34) + pad("응답만", 10) + pad("기록만", 10) + "사후 쿼리");
        Map<String, ApprovalService> all = new LinkedHashMap<>();
        all.put("올바른 구현", new ApprovalService());
        all.putAll(mutants());
        for (var e : all.entrySet()) {
            boolean byAnswer = false, byStored = false, byAudit = false;
            for (String id : CASES.keySet()) {
                for (Check c : play(id, e.getValue())) {
                    if (c.ok) continue;
                    if (c.seen == Seen.ANSWER) byAnswer = true;
                    if (c.seen == Seen.STORED) byStored = true;
                }
                if (count(HELD_WITHOUT_APPROVAL) + count(COUNT_MISMATCH) > 0) byAudit = true;
            }
            print((pad(e.getKey(), 34) + pad(byAnswer ? "들킴" : ".", 10) + pad(byStored ? "들킴" : ".", 10) + (byAudit ? "들킴" : ".")).stripTrailing());
        }
    }

    /** 틀린 구현이 처음 떨어진 시험에서 주고받은 응답과 남은 기록 */
    static void traces() throws Exception {
        Map<String, ApprovalService> all = new LinkedHashMap<>();
        all.put("올바른 구현", new ApprovalService());
        all.putAll(mutants());
        for (var e : all.entrySet())
            for (String id : CASES.keySet()) {
                boolean good = e.getKey().equals("올바른 구현");
                if (good && !id.equals("T3")) continue;
                List<String> bad = play(id, e.getValue()).stream().filter(c -> !c.ok).map(Check::what).toList();
                if (bad.isEmpty() && !good) continue;
                String answers = new ArrayList<>(events).stream().sorted(Comparator.comparingDouble(Event::ms)).filter(x -> x.text.startsWith("응답 ")).map(x -> x.text.substring(3)).collect(Collectors.joining(" | "));
                print("\n" + e.getKey() + " · " + id + " " + TITLES.get(id));
                print("  응답  " + answers);
                print("  기록  " + bikes() + ", 승인 A " + approvals("A") + "건 B " + approvals("B") + "건");
                print("  판정  " + (good ? "통과" : "떨어짐: " + String.join(" / ", bad)));
                break;
            }
    }

    /** 확보하기 직전마다 다른 사람이 빌렸다가 반납해서, 읽은 버전이 늘 옛것이 되게 해요 */
    // #region limit
    static void limit() throws Exception {
        reset(); events.clear(); t0 = System.nanoTime();
        int[] tries = {0};
        hook = (w, point, attempt) -> {
            if (point != Point.BEFORE_HOLD) return;
            tries[0]++;
            ddl("UPDATE bike SET version_no = version_no + 2 WHERE tenant_id = 'A' AND bike_id = 'B17'");
        };
        Response r = send(new ApprovalService(), "U1", req("U1", "k1", "B17"));
        hook = (w, p, n) -> {};
        print("시도 " + tries[0] + "번, 응답 " + r + ", 승인 " + approvals("A") + "건, B17 " + bike("A", "B17"));
    }
    // #endregion

    static void ddl(String sql) throws SQLException { try (Connection c = open(); Statement s = c.createStatement()) { s.execute(sql); } }
    static String uniqueNamed(String columns) {
        return mysql ? scalar("SELECT index_name FROM information_schema.statistics WHERE table_schema = 'dbbike' AND table_name = 'approval' AND non_unique = 0 GROUP BY index_name HAVING GROUP_CONCAT(column_name ORDER BY seq_in_index) = '" + columns + "'")
                     : scalar("SELECT conname FROM pg_constraint c WHERE conrelid = 'approval'::regclass AND contype = 'u' AND (SELECT string_agg(attname, ',' ORDER BY k.i) FROM unnest(c.conkey) WITH ORDINALITY k(n, i) JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = k.n) = '" + columns + "'");
    }
    /** 올바른 프로그램 그대로, 유니크 제약만 하나씩 빼요 */
    static void constraints() throws Exception {
        if (mysql) ddl("CREATE INDEX for_fk ON approval (tenant_id, bike_id)");      // 외래키가 쓸 인덱스를 따로 둬야 뺄 수 있어요
        StringBuilder head = new StringBuilder(pad("뺀 유니크 제약", 46));
        for (String id : CASES.keySet()) head.append(pad(id, 6));
        print(head.toString().stripTrailing());
        for (String columns : List.of("tenant_id,rider_id,operation_name,idem_key", "tenant_id,bike_id,held_version")) {
            reset();
            String name = uniqueNamed(columns);
            ddl(mysql ? "ALTER TABLE approval DROP INDEX " + name : "ALTER TABLE approval DROP CONSTRAINT " + name);
            StringBuilder line = new StringBuilder(pad(columns, 46));
            for (String id : CASES.keySet()) line.append(pad(play(id, new ApprovalService()).stream().allMatch(Check::ok) ? "." : "실패", 6));
            print(line.toString().stripTrailing());
            reset();
            ddl("ALTER TABLE approval ADD CONSTRAINT " + name + " UNIQUE (" + columns + ")");
        }
        if (mysql) ddl("DROP INDEX for_fk ON approval");
    }

    /** 준비된 두 요청을 아무 장치 없이 동시에 출발시켜요 */
    // #region together
    static List<Response> together(ApprovalService s, Request ra, Request rb)
            throws Exception {
        CountDownLatch go = new CountDownLatch(1);          // 출발 신호 하나뿐이에요
        try (ExecutorService two = Executors.newFixedThreadPool(2)) {
            var a = two.submit(() -> { go.await(); return send(s, "A", ra); });
            var b = two.submit(() -> { go.await(); return send(s, "B", rb); });
            go.countDown();
            return List.of(a.get(), b.get());
        }
    }
    // #endregion

    static boolean oneWinner(List<Response> r) {
        return r.stream().filter(x -> x.status == 201).count() == 1 && r.stream().filter(x -> x.code.equals("BIKE_UNAVAILABLE")).count() == 1
            && approvals("A") == 1 && bike("A", "B17").equals("HELD·8");
    }
    static boolean sameAnswer(List<Response> r) {
        return r.stream().allMatch(x -> x.status == 201) && r.stream().map(Response::approvalId).distinct().count() == 1
            && approvals("A") == 1 && bike("A", "B17").equals("HELD·8");
    }

    static void luck(int n) throws Exception {
        print("틀린 구현을 " + n + "번씩 시험해서 들킨 횟수");
        print(pad("틀린 구현", 34) + pad("차례로", 10) + pad("그냥 동시에", 14) + "겹치게 만듦");
        record Row(String mutant, boolean samePerson, String forced) {}
        for (Row w : List.of(new Row("조건 없이 UPDATE", false, "T3"), new Row("0행이면 바로 품절", true, "T7"), new Row("키를 먼저, 자전거를 나중에 읽음", true, "X4"))) {
            ApprovalService s = mutants().get(w.mutant);
            int[] caught = new int[3];
            for (int i = 0; i < n; i++) {
                Request a = req("U1", "k1", "B17"), b = w.samePerson ? req("U1", "k1", "B17") : req("U2", "k2", "B17");
                reset(); events.clear();
                List<Response> r = List.of(send(s, "A", a), send(s, "B", b));
                if (!(w.samePerson ? sameAnswer(r) : oneWinner(r))) caught[0]++;
                reset(); events.clear();
                r = together(s, a, b);
                if (!(w.samePerson ? sameAnswer(r) : oneWinner(r))) caught[1]++;
                if (!play(w.forced, s).stream().allMatch(Check::ok)) caught[2]++;
            }
            print(pad(w.mutant, 34) + pad(caught[0] + "", 10) + pad(caught[1] + "", 14) + caught[2]);
        }
    }

    static void repeat(int n) throws Exception {
        print("올바른 구현을 " + n + "번씩 겹쳐 본 결과");
        print(pad("시험", 44) + pad("통과", 8) + pad("A가 먼저", 12) + pad("B가 먼저", 12) + "대기를 확인함");
        for (String id : List.of("T3", "T7")) {
            int ok = 0, a = 0, b = 0, waited = 0;
            for (int i = 0; i < n; i++) {
                if (play(id, new ApprovalService()).stream().allMatch(Check::ok)) ok++;
                List<Event> ev = new ArrayList<>(events);
                String first = ev.stream().filter(e -> e.text.equals("COMMIT")).map(Event::who).findFirst().orElse("-");
                if (first.equals("A")) a++; else if (first.equals("B")) b++;
                if (ev.stream().anyMatch(e -> e.text.startsWith("(상대가 잠금을"))) waited++;
            }
            print(pad(id + " " + TITLES.get(id), 44) + pad(ok + "", 8) + pad(a + "", 12) + pad(b + "", 12) + waited);
        }
    }

    static ApprovalService named(String name) { return name.equals("올바른 구현") ? new ApprovalService() : mutants().get(name); }

    /** 정해 둔 자리에서 프로세스를 곧바로 끝내요. finally도 롤백도 실행되지 않아요 */
    static void die(Point where, String impl) throws Exception {
        hook = (w, p, n) -> { if (p == where) Runtime.getRuntime().halt(137); };
        send(named(impl), "서버", req("U1", "k1", "B17"));
    }

    static void crash(String engine) throws Exception {
        Map<Point, String> places = new LinkedHashMap<>();
        places.put(Point.BEFORE_HOLD, "확보하기 전"); places.put(Point.AFTER_HOLD, "확보한 뒤");
        places.put(Point.AFTER_RECORD, "승인을 적은 뒤"); places.put(Point.AFTER_COMMIT, "커밋한 뒤");
        print(pad("구현", 24) + pad("서버가 죽은 자리", 20) + pad("죽은 직후", 24) + "같은 키로 다시 보내면");
        for (String impl : List.of("올바른 구현", "트랜잭션으로 안 묶음"))
            for (var e : places.entrySet()) {
                reset();
                int code = new ProcessBuilder("java", "-cp", System.getProperty("java.class.path"), "java/ApprovalLab.java", engine, "die", e.getKey().name(), impl)
                        .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
                if (code != 137) throw new IllegalStateException("죽지 않았어요: 종료 코드 " + code);
                waitUntilNobodyIsConnected();
                String left = bike("A", "B17") + ", 승인 " + approvals("A") + "건";
                Response again = send(named(impl), "서버", req("U1", "k1", "B17"));
                print(pad(impl, 24) + pad(e.getValue(), 20) + pad(left, 24) + again.status + " " + again.code + (again.replayed ? " (다시 돌려줌)" : "") + ", 승인 " + approvals("A") + "건");
            }
    }
    /** 죽은 서버의 연결을 DB가 정리할 때까지 기다려요 */
    static void waitUntilNobodyIsConnected() throws Exception {
        String sql = mysql ? "SELECT COUNT(*) FROM information_schema.processlist WHERE db = 'dbbike' AND id <> CONNECTION_ID()"
                           : "SELECT COUNT(*) FROM pg_stat_activity WHERE datname = 'dbbike' AND pid <> pg_backend_pid()";
        for (int i = 0; i < 100 && count(sql) > 0; i++) Thread.sleep(50);
    }
}
