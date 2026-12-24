package study.ch12;

import org.junit.jupiter.api.Test;
import study.unlock.FakeDevice;
import study.unlock.FakeDevice.Scene;
import study.unlock.Result;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 네 장면을 따로따로. 하나가 실패해도 나머지는 계속 돌아요. */
class UnlockTests {
    // #region four
    @Test void 응답이_오면_열림이다() {
        check(Scene.ACK, Result.OPENED, 1, List.of());
    }
    @Test void 응답을_잃어도_기록을_찾으면_열림이다() {
        check(Scene.LOST_KNOWN, Result.OPENED, 1, List.of("D1"));
    }
    @Test void 움직였지만_확인하지_못하면_모름이다() {
        check(Scene.LOST_UNKNOWN, Result.PENDING, 1, List.of("D1"));
    }
    @Test void 도착하지_않아도_모름이다() {
        check(Scene.NOT_DELIVERED, Result.PENDING, 0, List.of("D1"));
    }

    // #endregion

    // #region check
    void check(Scene scene, Result expected, int effects, List<String> asked) {
        FakeDevice device = new FakeDevice(scene);                  // 매번 새 장치

        Result actual = UnlockerUnderTest.open(device, "D1");

        assertAll(() -> assertEquals(expected, actual, "돌려준 답"),
                () -> assertEquals(List.of("D1"), device.sent, "보낸 명령"),
                () -> assertEquals(asked, device.asked, "물어본 명령"),
                () -> assertEquals(effects, device.effects, "움직인 횟수"));
    }
    // #endregion
}
