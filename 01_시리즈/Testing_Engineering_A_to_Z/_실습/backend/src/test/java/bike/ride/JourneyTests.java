package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.function.BooleanSupplier;

import static bike.ride.RideTest.Data.*;
import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 대여 요청부터 보상까지. 진짜 HTTP 서버와 MySQL, 모형 자물쇠를 이은 통합 검사예요. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @RideTest
class JourneyTests {
    static final Gate gate = new Gate();
    @DynamicPropertySource static void device(DynamicPropertyRegistry r) { r.add("device.url", gate::url); r.add("device.wait-ms", () -> 1_000); }

    @LocalServerPort int port;
    @Autowired FeeDesk fees;
    @Autowired RideBook book;
    @Autowired RewardRelay relay;
    @MockitoSpyBean RideOutbox outbox;
    @Autowired RideTest.Hands clock;
    @Autowired RideTest.Numbers numbers;
    @Autowired JdbcClient jdbc;
    final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach void seed() { empty(jdbc); numbers.restart(); clock.set("09:00:30"); }

    // #region good
    @Test void 정상_여정() throws Exception {
        gate.restart(false);

        assertEquals("A1", approve("k1"));                  // 대여 요청
        assertEquals("보냄 1, 물음 0, 움직임 1", gate.told());
        fees.settle("A", "R1", at("10:05:00"));             // 타는 중의 정산
        clock.set("10:15:40");
        assertEquals(204, giveBack("10:15:37"));            // 바로 온 반납
        relay.deliver();                                    // 보상

        assertEquals("1:200 2:200", rows(jdbc, "fee_charge", "A"));
        assertEquals("", rows(jdbc, "fee_correction", "A"));
        sameResult();
    }
    // #endregion

    // #region bad
    @Test void 복구_여정() throws Exception {
        gate.restart(true);                                 // 문은 열고 답은 안 해요

        cutAfterCommit("k1");                               // 커밋됐는데 답을 못 읽음
        assertEquals("A1", approve("k1"));                  // 같은 키로 다시
        until(() -> count(jdbc, "ride") == 1);              // 물어봐서 열린 것을 앎
        assertEquals("보냄 1, 물음 1, 움직임 1", gate.told());

        fees.settle("A", "R1", at("10:31:00"));             // 반납을 모른 채 정산
        assertEquals("1:200 2:200 3:200 4:200", rows(jdbc, "fee_charge", "A"));
        clock.set("10:32:00");
        assertEquals(204, giveBack("10:15:37"));            // 늦게 온 반납
        assertEquals(204, giveBack("10:15:37"));            // 같은 통지가 또

        rewardTwice();                                      // 지급하고 적기 전에 죽음, E2도 옴
        assertEquals("3:-200 4:-200", rows(jdbc, "fee_correction", "A"));
        sameResult();
    }
    // #endregion

    static class Died extends RuntimeException {}
    // #region reward
    void rewardTwice() {
        doThrow(new Died()).doCallRealMethod().when(outbox).markSent(any());
        assertThrows(Died.class, relay::deliver);                   // 지급은 커밋됨
        outbox.reward(book.find("A", "R1").orElseThrow());          // 같은 대여의 E2
        relay.deliver();                                            // E1이 또, E2도
    }
    // #endregion

    // #region same
    /** 길은 달라도 끝은 같아야 해요. HTTP, 상태, 원장, 지갑을 모두 봐요. */
    void sameResult() throws Exception {
        assertAll(
                () -> assertEquals(1, count(jdbc, "approval"), "승인"),
                () -> assertEquals(1, count(jdbc, "ride"), "대여"),
                () -> assertEquals("AVAILABLE 9", bike(jdbc, "A"), "자전거"),
                () -> assertEquals("{\"rideId\":\"R1\",\"bikeId\":\"B17\","
                        + "\"returned\":true,\"won\":400}", see("R1"), "화면"),
                () -> assertEquals(1, count(jdbc, "reward_grant"), "보상"),
                () -> assertEquals(1_200, points(jdbc, "A"), "점수"));
        System.out.println(story());
    }
    // #endregion

    String story() {
        return "문 " + gate.told() + " / 부과 " + rows(jdbc, "fee_charge", "A") + " / 보정 " + (rows(jdbc, "fee_correction", "A").isEmpty() ? "없음" : rows(jdbc, "fee_correction", "A"))
                + "\n  받은 이벤트 " + count(jdbc, "inbox") + "건, 보상 " + count(jdbc, "reward_grant") + "건, 점수 " + points(jdbc, "A") + ", 자전거 " + bike(jdbc, "A");
    }
    HttpRequest.Builder to(String path) { return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/tenants/A" + path)).header("Authorization", "Bearer test-U1").header("Content-Type", "application/json"); }
    HttpResponse<String> send(HttpRequest.Builder r) throws Exception { return http.send(r.build(), HttpResponse.BodyHandlers.ofString()); }
    String approve(String key) throws Exception {
        var reply = send(to("/approvals").header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"B17\"}")));
        assertEquals(201, reply.statusCode(), reply.body());
        return reply.body().replaceAll(".*\"approvalId\":\"(\\w+)\".*", "$1");
    }
    int giveBack(String time) throws Exception { return send(to("/returns").POST(HttpRequest.BodyPublishers.ofString("{\"rideId\":\"R1\",\"returnedAt\":\"2026-05-18T" + time + "+09:00\"}"))).statusCode(); }
    String see(String ride) throws Exception { return send(to("/rides/" + ride).GET()).body(); }

    void cutAfterCommit(String key) throws Exception {
        String body = "{\"bikeId\":\"B17\"}";
        try (var socket = new Socket("localhost", port)) {
            socket.getOutputStream().write(("POST /tenants/A/approvals HTTP/1.1\r\nHost: localhost\r\nAuthorization: Bearer test-U1\r\nIdempotency-Key: " + key + "\r\nContent-Type: application/json\r\nContent-Length: " + body.length() + "\r\n\r\n" + body).getBytes(StandardCharsets.UTF_8));
            until(() -> count(jdbc, "approval") == 1);
        }
    }
    static void until(BooleanSupplier done) throws Exception {
        for (long end = System.nanoTime() + 10_000_000_000L; !done.getAsBoolean(); Thread.sleep(20))
            if (System.nanoTime() > end) fail("10초 동안 안 일어남");
    }
}
