package pebble.part9;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;

import pebble.LabTest;
import pebble.bike.ApprovalNumbers;
import pebble.bike.ApprovalProbe;
import pebble.bike.ApprovalProbe.Step;
import pebble.lab.LabData;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 34장, 실습 D. T1~T7을 세 가지 확보 방법에 똑같이 적용해요. */
@AutoConfigureMockMvc
@Import(ApprovalScenarios.Script.class)
abstract class ApprovalScenarios extends LabTest {

    /** 두 요청의 순서를 맞추는 대본이에요. 기다릴 때는 항상 5초 제한을 둬요. */
    @TestConfiguration(proxyBeanMethods = false)
    static class Script {
        interface Scene { void at(String worker, Step step) throws Exception; }
        static volatile Scene scene = (worker, step) -> {};
        static final AtomicInteger number = new AtomicInteger();

        @Bean ApprovalProbe probe() {
            return new ApprovalProbe() {
                @Override public void reached(Step step) {
                    try { scene.at(Thread.currentThread().getName(), step); }
                    catch (RuntimeException e) { throw e; }
                    catch (Exception e) { throw new IllegalStateException(e); }
                }
            };
        }
        @Bean ApprovalNumbers numbers() { return () -> "R" + number.incrementAndGet(); }
    }

    record Reply(int status, String body) {
        String approvalId() { return body.replaceAll("(?s).*\"approvalId\":\"(\\w+)\".*", "$1"); }
        String code() { return body.contains("\"code\"") ? body.replaceAll("(?s).*\"code\":\"(\\w+)\".*", "$1") : ""; }
        String shown() { return status == 201 ? "201 " + approvalId() + " " + body.replaceAll("(?s).*\"heldVersion\":(\\d+).*", "버전 $1") : status == 0 ? body : status + " " + code(); }
    }

    @Autowired MockMvcTester mvc;
    @Value("${pebble.hold-by}") String holdBy;

    Observation log;

    @BeforeEach void script() { Script.scene = (worker, step) -> {}; Script.number.set(0); }

    void start(String test) { log = Observation.start("34-" + holdBy + "-" + test); }

    // #region call
    /** 실제 HTTP 요청과 같은 경로(컨트롤러, 예외 변환)를 지나요. */
    Reply call(String rider, String tenant, String bike, String key) {
        var result = mvc.post().uri("/tenants/{t}/bikes/{b}/approvals", tenant, bike)
                .header("X-Lab-Rider", rider).header("Idempotency-Key", key).exchange();
        if (result.getUnresolvedException() != null) return new Reply(0, "처리하지 못한 예외(서버라면 500)");
        return new Reply(result.getResponse().getStatus(), new String(result.getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8));
    }
    // #endregion

    @Test @DisplayName("T1: 처음 승인하면 자전거 한 대만 HELD·8이 된다")
    void t1() {
        start("T1");
        Reply first = record("요청1", () -> call("U1", "A", "B17", "k1"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(first.status()).isEqualTo(201);
        LabData.reset(jdbc);
        script();
        Observation sql = Observation.start("34-" + holdBy + "-sql");
        call("U1", "A", "B17", "k1");
        sql.sql().save();
    }

    @Test @DisplayName("T2: 커밋한 뒤 응답을 잃고 다시 보내도 처음 승인을 돌려준다")
    void t2() {
        start("T2");
        record("요청1", () -> { call("U1", "A", "B17", "k1"); return new Reply(0, "응답 유실(커밋은 끝났어요)"); });     // 응답을 버려요
        Reply again = record("재전송", () -> call("U1", "A", "B17", "k1"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(again.status()).isEqualTo(201);
        assertThat(again.approvalId()).isEqualTo("R1");
    }

    @Test @DisplayName("T3: 두 사람이 같은 자전거를 두고 겨루면 한 명만 승인된다")
    void t3() {
        start("T3");
        meetOnce();
        Map<String, Reply> replies = race("요청1", () -> call("U1", "A", "B17", "k1"), "요청2", () -> call("U2", "A", "B17", "k2"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(replies.values()).extracting(Reply::status).containsExactlyInAnyOrder(201, 409);
        assertThat(replies.values()).extracting(Reply::code).containsExactlyInAnyOrder("", "BIKE_UNAVAILABLE");
    }

    @Test @DisplayName("T4: 같은 키를 다른 자전거에 쓰면 거절하고 그 자전거는 그대로다")
    void t4() {
        start("T4");
        record("요청1", () -> call("U1", "A", "B17", "k1"));
        Reply reused = record("요청2", () -> call("U1", "A", "B18", "k1"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(reused.status() + " " + reused.code()).isEqualTo("409 KEY_REUSED");
    }

    @Test @DisplayName("T4 동시: 같은 키가 다른 자전거로 동시에 오면 진 쪽의 자전거 변경도 되돌린다")
    void t4Overlapped() {
        start("T4b");
        meetOnce();
        Map<String, Reply> replies = race("요청1", () -> call("U1", "A", "B17", "k1"), "요청2", () -> call("U1", "A", "B18", "k1"));
        String winner = replies.get("요청1").status() == 201 ? "A/B17=HELD·8 A/B18=AVAILABLE·7" : "A/B17=AVAILABLE·7 A/B18=HELD·8";
        finish(winner + " B/B17=AVAILABLE·7", 1);
        assertThat(replies.values()).extracting(Reply::code).containsExactlyInAnyOrder("", "KEY_REUSED");
    }

    @Test @DisplayName("T5: 다른 지역은 재전송이어도 403이고 아무것도 읽지 않는다")
    void t5() {
        start("T5");
        Reply other = record("요청1", () -> call("U1", "B", "B17", "k1"));
        assertThat(other.status()).isEqualTo(403);
        Reply missing = record("요청2", () -> call("U1", "B", "없는자전거", "k1"));
        assertThat(missing.shown()).as("있는 자전거인지 알려 주지 않는다").isEqualTo(other.shown());
        assertThat(other.body()).doesNotContain("HELD", "AVAILABLE", "heldVersion");
        finish("A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 0);
    }

    @Test @DisplayName("T6: SQL을 보낸 뒤 커밋 전에 실패하면 모두 되돌고, 다시 하면 한 건이다")
    void t6() {
        for (Step crash : List.of(Step.BIKE_HELD, Step.APPROVAL_SAVED)) {
            LabData.reset(jdbc);
            script();
            start(crash == Step.BIKE_HELD ? "T6a" : "T6b");
            Script.scene = (worker, step) -> { if (worker.equals("요청1") && step == crash) throw new IllegalStateException("실습용 장애"); };
            record("요청1", () -> call("U1", "A", "B17", "k1"));
            log.line("실패 직후   %s", committed());
            assertThat(committed()).isEqualTo("A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7, 승인 []");
            Reply retry = record("재시도", () -> call("U1", "A", "B17", "k1"));
            finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
            assertThat(retry.status()).isEqualTo(201);
        }
    }

    @Test @DisplayName("T7: 같은 요청 두 건이 겹치면 같은 승인으로 모인다")
    void t7() {
        start("T7");
        meetOnce();
        Map<String, Reply> replies = race("요청1", () -> call("U1", "A", "B17", "k1"), "요청2", () -> call("U1", "A", "B17", "k1"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(replies.values()).extracting(Reply::status).containsExactly(201, 201);
        assertThat(replies.values()).extracting(Reply::approvalId).containsOnly("R1");
    }

    @Test @DisplayName("T7 늦은 쪽: 키를 확인한 뒤에 첫 요청이 커밋해도 남이 가져갔다고 말하지 않는다")
    void t7Late() throws Exception {
        start("T7b");
        CountDownLatch checked = new CountDownLatch(1), committed = new CountDownLatch(1);
        Script.scene = (worker, step) -> {
            if (worker.equals("요청2") && step == Step.KEY_CHECKED && checked.getCount() == 1) {
                checked.countDown();                                              // 키가 없는 것을 확인했어요
                if (!committed.await(5, TimeUnit.SECONDS)) throw new TimeoutException("첫 요청이 끝나지 않았어요");
            }
        };
        var late = start("요청2", () -> call("U1", "A", "B17", "k1"));
        assertThat(checked.await(5, TimeUnit.SECONDS)).isTrue();
        Reply first = record("요청1", () -> call("U1", "A", "B17", "k1"));
        committed.countDown();
        Reply second = late.join();
        log.line("%-7s %s", "요청2", second.shown()).line(trail("요청2"));
        finish("A/B17=HELD·8 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(second).isEqualTo(first);
    }

    @Test @DisplayName("0행의 다른 이유: 그 사이 다녀간 사람이 있으면 다시 해서 성공하고, 없는 자전거면 404다")
    void otherReasons() {
        start("stale");
        Step where = holdBy.equals("locking") ? Step.KEY_CHECKED : Step.BIKE_READ;
        AtomicInteger first = new AtomicInteger();
        Script.scene = (worker, step) -> {
            if (step == where && first.getAndIncrement() == 0) SqlTrace.verify(() -> elsewhere(() -> jdbc.update("update bike set version_no = 9 where tenant_id = 'A' and bike_id = 'B17'")));   // 누가 확보했다가 돌려줬어요
        };
        Reply late = record("요청1", () -> call("U1", "A", "B17", "k1"));
        finish("A/B17=HELD·10 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 1);
        assertThat(late.status()).isEqualTo(201);
        LabData.reset(jdbc);
        script();
        start("missing");
        Reply missing = record("요청1", () -> call("U1", "A", "B99", "k1"));
        finish("A/B17=AVAILABLE·7 A/B18=AVAILABLE·7 B/B17=AVAILABLE·7", 0);
        assertThat(missing.status() + " " + missing.code()).isEqualTo("404 BIKE_NOT_FOUND");
    }

    /** 다른 스레드의 다른 트랜잭션에서 커밋까지 해요. */
    private Object elsewhere(Runnable work) {
        Thread other = Thread.ofPlatform().name("다른 사람").start(() -> tx.executeWithoutResult(s -> work.run()));
        try { other.join(Duration.ofSeconds(5)); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        return null;
    }

    // #region meet
    /** 두 요청이 모두 "아직 아무도 안 가져갔다"를 본 뒤에 출발하게 해요. 다시 시도할 때는 기다리지 않아요. */
    void meetOnce() {
        // 먼저 잠그는 방식은 둘째 요청이 자전거를 읽지 못하고 기다려요.
        // 그래서 키를 확인한 자리에서 만나요
        Step where = holdBy.equals("locking") ? Step.KEY_CHECKED : Step.BIKE_READ;
        CyclicBarrier both = new CyclicBarrier(2);
        Set<String> met = ConcurrentHashMap.newKeySet();
        Script.scene = (worker, step) -> {
            if (step == where && met.add(worker))
                both.await(5, TimeUnit.SECONDS);     // 상대가 안 오면 5초 뒤에 실패해요
        };
    }
    // #endregion

    // #region workers
    /** 요청마다 스레드 하나예요. EntityManager도 엔티티도 나누지 않고, 결과 값만 돌려줘요. */
    private static final class Worker {
        private final Thread thread;
        private volatile Reply reply;
        private volatile Throwable failure;

        Worker(String name, Callable<Reply> work) {
            thread = Thread.ofPlatform().name(name).start(() -> {
                try { reply = work.call(); } catch (Throwable e) { failure = e; }
            });
        }

        Reply join() {
            try { thread.join(Duration.ofSeconds(20)); }
            catch (InterruptedException e) { throw new IllegalStateException(e); }
            if (thread.isAlive()) {
                thread.interrupt();
                throw new IllegalStateException("20초 안에 끝나지 않았어요");
            }
            if (failure != null) throw new IllegalStateException(failure);
            return reply;
        }
    }
    // #endregion

    private Worker start(String name, Callable<Reply> work) { return new Worker(name, work); }

    Reply record(String name, Callable<Reply> work) {
        Reply reply = start(name, work).join();
        log.line("%-7s %s", name, reply.shown()).line(trail(name));
        return reply;
    }

    Map<String, Reply> race(String a, Callable<Reply> first, String b, Callable<Reply> second) {
        Worker one = start(a, first), two = start(b, second);
        Map<String, Reply> replies = new LinkedHashMap<>();
        replies.put(a, one.join());
        replies.put(b, two.join());
        replies.forEach((name, reply) -> log.line("%-7s %s", name, reply.shown()).line(trail(name)));
        return replies;
    }

    /** 한 요청이 보낸 SQL을 트랜잭션마다 한 줄로 줄여요. */
    static String trail(String worker) {
        List<String> lines = new ArrayList<>();
        List<String> steps = new ArrayList<>();
        for (SqlTrace.Event e : SqlTrace.events()) {
            if (!e.thread.equals(worker) || e.kind.startsWith("connection")) continue;
            if (e.kind.equals("commit") || e.kind.equals("rollback")) {
                lines.add("  트랜잭션 " + (lines.size() + 1) + ": " + String.join(", ", steps) + (steps.isEmpty() ? "" : ", ") + e.kind);
                steps.clear();
                continue;
            }
            String sql = e.sql.toLowerCase();
            String what = sql.startsWith("update bike") ? "자전거 UPDATE " + e.rows + "행"
                    : sql.startsWith("insert into approval") ? "승인 INSERT" + (e.error == null ? " " + e.rows + "행" : "")
                    : sql.contains("from approval") ? "키 조회 " + e.rows + "행"
                    : sql.contains("from bike") ? (sql.contains(" for ") ? "자전거 잠금 조회 " : "자전거 조회 ") + e.rows + "행" : e.sql;
            steps.add(what + (e.error == null ? "" : " 실패(" + e.error.replaceAll(":.*", "") + ")"));
        }
        return lines.isEmpty() ? "  (SQL 없음)" : String.join("\n", lines);
    }

    // #region committed
    /** 모든 요청이 끝난 뒤 새 연결에서 JDBC로 읽어요. 영속성 컨텍스트를 거치지 않아요. */
    String committed() {
        return SqlTrace.verify(() -> tx.execute(status -> {
            List<String> bikes = jdbc.queryForList("""
                    select concat(tenant_id, '/', bike_id, '=', bike_state, '·', version_no)
                    from bike order by tenant_id, bike_id""", String.class);
            List<String> approvals = jdbc.queryForList("""
                    select concat(approval_id, ' ', rider_id, ' ', idem_key, ' ',
                                  bike_id, ' v', held_version)
                    from approval order by approval_id""", String.class);
            return String.join(" ", bikes) + ", 승인 " + approvals;
        }));
    }
    // #endregion

    private void finish(String bikes, int approvals) {
        String state = committed();
        log.line("커밋된 상태 %s", state).save();
        assertThat(state).startsWith(bikes);
        assertThat(state.contains("승인 []") ? 0 : state.substring(state.indexOf("승인 [")).split(",").length).isEqualTo(approvals);
    }
}
