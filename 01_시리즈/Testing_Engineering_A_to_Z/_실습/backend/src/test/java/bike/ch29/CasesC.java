package bike.ch29;

import bike.*;
import bike.approval.*;
import bike.race.*;
import bike.race.UnsureCommit.How;
import bike.unlock.UnlockPort;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** C01부터 C12까지. 어느 DB에 붙을지는 자식 클래스가 정해요. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient
@Import({Meeting.Config.class, UnsureCommit.Config.class})
@TestMethodOrder(MethodOrderer.DisplayName.class)
abstract class CasesC {
    @Autowired ApprovalDesk desk;
    @Autowired BikeRepository bikes;
    @Autowired JdbcClient jdbc;
    @Autowired RestTestClient client;
    @LocalServerPort int port;
    @MockitoBean UnlockPort lock;

    @BeforeEach void seed() { Meeting.none(); UnsureCommit.next = How.잘_됨; Seed.reset(jdbc); }
    @AfterEach void open() { Meeting.none(); }

    // #region helpers
    Approval ask(String rider, String key, String bike) {
        return desk.approve(new ApproveCommand("A", rider, key, bike));
    }
    void state(String b17, String b18, int approvals) {
        assertAll(() -> assertEquals(b17, Seed.bike(jdbc, "A", "B17"), "A의 B17"),
                () -> assertEquals(b18, Seed.bike(jdbc, "A", "B18"), "A의 B18"),
                () -> assertEquals(FREE, Seed.bike(jdbc, "B", "B17"), "B의 B17"),
                () -> assertEquals(approvals, Seed.approvals(jdbc), "승인"));
    }
    static final String FREE = "AVAILABLE 7";       // 아무도 안 빌린 처음 상태
    // #endregion
    int http(String tenant, String rider, String key) {
        return client.post().uri("/tenants/" + tenant + "/approvals").header("Authorization", "Bearer test-" + rider).header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).body(Json.B17).exchange().returnResult().getStatus().value();
    }
    void refused(String code, Two.Work work) { assertEquals("거절 " + code, Two.run1(work)); }

    @Test @DisplayName("C01 처음 승인") void c01() {
        assertEquals(201, http("A", "U1", "k1"));
        state("HELD 8", FREE, 1);
        verify(lock, times(1)).send(any(), any());
    }

    // #region c02
    @Test @DisplayName("C02 답을 잃고 다시 보냄") void c02() throws Exception {
        try (var socket = new Socket("localhost", port)) {
            socket.getOutputStream().write(rawRequest("k1"));
            until(() -> Seed.approvals(jdbc) == 1);         // 커밋된 것을 보고
        }                                                   // 답을 읽지 않고 끊어요
        String first = jdbc.sql("SELECT approval_id FROM approval")
                .query(String.class).single();

        assertEquals(first, ask("U1", "k1", "B17").number());
        state("HELD 8", FREE, 1);
    }
    // #endregion

    @Test @DisplayName("C03 다른 두 사람이 같은 자전거") void c03() throws Exception {
        Meeting.bothAfter("findById");
        var told = Two.run(() -> ask("U1", "k1", "B17"), () -> ask("U2", "k2", "B17"));
        assertEquals(List.of(1L, 1L), List.of(Two.count(told, "승인"), Two.count(told, "거절 BIKE_UNAVAILABLE")), told.toString());
        state("HELD 8", FREE, 1);
    }

    @Test @DisplayName("C04 같은 키로 다른 자전거") void c04() {
        ask("U1", "k1", "B17");
        refused("KEY_REUSED", () -> ask("U1", "k1", "B18"));
        state("HELD 8", FREE, 1);
    }

    @Test @DisplayName("C05 다른 지역") void c05() {
        assertEquals(403, http("B", "U1", "k1"));
        state(FREE, FREE, 0);
    }

    @Test @DisplayName("C06 저장 전에 실패하고 다시") void c06() {
        Meeting.after("hold", () -> { throw new IllegalStateException("자전거를 잡은 뒤 실패"); });
        assertThrows(IllegalStateException.class, () -> ask("U1", "k1", "B17"));
        state(FREE, FREE, 0);
        Meeting.none();
        ask("U1", "k1", "B17");
        state("HELD 8", FREE, 1);
    }

    // #region c07
    @Test @DisplayName("C07 같은 요청 둘이 겹침") void c07() throws Exception {
        Meeting.bothAfter("findById");

        var told = Two.run(() -> ask("U1", "k1", "B17"), () -> ask("U1", "k1", "B17"));

        assertEquals(1, Set.copyOf(told).size(), told.toString());   // 둘이 같은 답이에요
        assertTrue(told.get(0).startsWith("승인"), told.toString());
        state("HELD 8", FREE, 1);
    }
    // #endregion

    // #region c08
    @Test @DisplayName("C08 같은 키로 두 자전거를 동시에") void c08() throws Exception {
        Meeting.bothAfter("hold");                  // 둘 다 자기 자전거를 잡은 다음에 만나요

        var told = Two.run(() -> ask("U1", "k1", "B17"), () -> ask("U1", "k1", "B18"));

        assertEquals(1, Two.count(told, "거절 KEY_REUSED"), told.toString());
        boolean first = told.get(0).startsWith("승인");
        state(first ? "HELD 8" : FREE, first ? FREE : "HELD 8", 1);  // 진 쪽은 풀렸어요
    }
    // #endregion

    @Test @DisplayName("C09 두 사람이 같은 키") void c09() {
        ask("U1", "k1", "B17"); ask("U2", "k1", "B18");
        state("HELD 8", "HELD 8", 2);
    }

    // #region c10
    @Test @DisplayName("C10 늦은 작업") void c10() throws Exception {
        var read = new CountDownLatch(1); var go = new CountDownLatch(1);
        try (var worker = Executors.newSingleThreadExecutor()) {
            Meeting.after("findById", () -> { read.countDown(); go.await(5, SECONDS); });
            var late = worker.submit(() -> Two.run1(() -> ask("U1", "k1", "B17")));
            assertTrue(read.await(5, SECONDS));             // 7을 읽고 멈췄어요
            Meeting.none();
            desk.giveBack("A", ask("U2", "k2", "B17").number());    // 그 사이 8, 9가 됐어요
            go.countDown();

            assertEquals("거절 BIKE_CHANGED", late.get(5, SECONDS));
            state("AVAILABLE 9", FREE, 1);
        }
        assertEquals(10, ask("U1", "k3", "B17").heldVersion());     // 새 명령은 9에서 시작해요
    }
    // #endregion

    // #region c11
    @Test @DisplayName("C11 반납하고 다른 사람이 빌린 뒤 옛 요청") void c11() {
        Approval old = ask("U1", "k1", "B17");
        desk.giveBack("A", old.number());
        ask("U2", "k2", "B17");

        Approval again = ask("U1", "k1", "B17");
        assertEquals(old.number() + " 8", again.number() + " " + again.heldVersion());
        assertFalse(desk.giveBack("A", old.number()));      // 옛 승인으로는 못 풀어요
        state("HELD 10", FREE, 2);
    }
    // #endregion

    // #region c12
    @ParameterizedTest(name = "C12 {0}") @EnumSource(names = "잘_됨", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("C12 커밋했는지 모름") void c12(How how) {
        UnsureCommit.next = how;
        assertEquals("오류 TransactionSystemException", Two.run1(() -> ask("U1", "k1", "B17")));
        int saved = Seed.approvals(jdbc);

        ask("U1", "k1", "B17");                             // 같은 키로 다시 물어요
        state("HELD 8", FREE, 1);
        System.out.printf("  %s: 바로 본 승인 %d건, 다시 한 뒤 1건, 여는 명령 %d번%n",
                how, saved, mockingDetails(lock).getInvocations().size());
    }
    // #endregion

    // #region yet
    @Test @DisplayName("C12 아직 안 보인다고 실패는 아님") void notYet() throws Exception {
        var held = new CountDownLatch(1); var go = new CountDownLatch(1);
        try (var worker = Executors.newSingleThreadExecutor()) {
            Meeting.after("hold", () -> { held.countDown(); go.await(5, SECONDS); });
            var slow = worker.submit(() -> Two.run1(() -> ask("U1", "k1", "B17")));
            assertTrue(held.await(5, SECONDS));

            assertEquals(0, Seed.approvals(jdbc));          // 지금은 없어요
            go.countDown();
            slow.get(5, SECONDS);
            assertEquals(1, Seed.approvals(jdbc));          // 조금 뒤에 생겼어요
        }
    }
    // #endregion

    static byte[] rawRequest(String key) {
        return ("POST /tenants/A/approvals HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer test-U1\r\nIdempotency-Key: " + key
                + "\r\nContent-Type: application/json\r\nContent-Length: " + Json.B17.length() + "\r\n\r\n" + Json.B17).getBytes();
    }
    static void until(BooleanSupplier ok) throws Exception {
        for (long end = System.nanoTime() + 5_000_000_000L; !ok.getAsBoolean(); Thread.sleep(10)) if (System.nanoTime() > end) throw new AssertionError("5초 안에 저장되지 않음");
    }
    interface BooleanSupplier { boolean getAsBoolean(); }
}
