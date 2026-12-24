package study.ch26;

import org.junit.jupiter.api.Test;
import study.http.LockServer;
import study.http.LockServer.Scene;
import study.unlock.*;

import java.net.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

/** 12장의 네 장면을 진짜 HTTP로 돌려요. {@code -Dunlock=retry}면 답이 없을 때 또 보내는 결함이 켜져요. */
class HttpUnlockTests {
    // #region four
    @Test void B01_응답이_왔다() throws Exception {
        check(Scene.ACK, Result.OPENED, 1, List.of());
    }
    @Test void B02_답은_잃었지만_기록을_찾았다() throws Exception {
        check(Scene.LOST_KNOWN, Result.OPENED, 1, List.of("D1"));
    }
    @Test void B03_움직였지만_확인하지_못했다() throws Exception {
        check(Scene.LOST_UNKNOWN, Result.PENDING, 1, List.of("D1"));
    }
    @Test void B04_도착하지_않았다() throws Exception {
        check(Scene.NOT_DELIVERED, Result.PENDING, 0, List.of("D1"));
    }
    // #endregion

    // #region check
    void check(Scene scene, Result expected, int effects, List<String> asked)
            throws Exception {
        try (var lock = new LockServer(scene)) {
            Device device = new HttpDevice(lock.uri(), limit(scene));
            Result actual = open(device, "D1");

            assertAll(() -> assertEquals(expected, actual, "돌려준 답"),
                    () -> assertEquals(1, lock.attempts, "보낸 횟수"),
                    () -> assertEquals(effects, lock.effects, "문이 움직인 횟수"),
                    () -> assertEquals(asked, lock.asked, "물어본 명령"));
        }
    }
    // #endregion

    /** 답이 오지 않는 장면만 1초를 기다려요. 나머지는 넉넉히 둬요. */
    static Duration limit(Scene scene) {
        return Duration.ofSeconds(scene == Scene.LOST_KNOWN || scene == Scene.LOST_UNKNOWN ? 1 : 10);
    }

    // #region nobody
    @Test void 연결조차_되지_않았다() throws Exception {
        int closed;
        try (var socket = new ServerSocket(0)) { closed = socket.getLocalPort(); }  // 아무도 듣지 않는 포트
        var device = new HttpDevice(URI.create("http://localhost:" + closed), Duration.ofSeconds(10));

        var e = assertThrows(TimeoutException.class, () -> device.send("D1"));
        assertEquals("연결 실패: ConnectException", e.getMessage());
    }
    // #endregion

    static Result open(Device device, String command) throws TimeoutException {
        if (!"retry".equals(System.getProperty("unlock"))) return new Unlocker(device).open(command);
        for (int i = 0; i < 2; i++) try { device.send(command); return Result.OPENED; } catch (TimeoutException again) { /* 결함: 또 보내요 */ }
        return device.lookup(command);
    }
}
