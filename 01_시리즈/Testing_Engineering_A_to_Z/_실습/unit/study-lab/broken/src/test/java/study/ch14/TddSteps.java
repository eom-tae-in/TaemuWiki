package study.ch14;

import org.junit.jupiter.api.Test;
import study.unlock.*;
import study.unlock.FakeDevice.Scene;

import java.util.List;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 무턱대고 다시 보내는 결함을 세 걸음에 고쳐요. -Dstep=1, 2, 3 */
class TddSteps {
    // #region test
    @Test void 결과를_모르면_다시_보내지_않는다() {
        var device = new FakeDevice(Scene.LOST_UNKNOWN);

        Result result = open(device, "D1");

        assertEquals(List.of("D1"), device.sent, "보낸 명령");
        assertEquals(Result.PENDING, result);
    }
    // #endregion

    static Result open(Device device, String id) {
        return switch (System.getProperty("step", "1")) {
            case "1" -> step1(device, id);
            case "2" -> step2(device, id);
            default -> new Unlocker(device).open(id);
        };
    }

    // #region step1
    static Result step1(Device device, String id) {
        for (int tries = 0; tries < 2; tries++) {
            try { device.send(id); return Result.OPENED; }
            catch (TimeoutException noReply) { /* 다시 보내요 */ }
        }
        return device.lookup(id);
    }
    // #endregion

    // #region step2
    static Result step2(Device device, String id) {
        for (int tries = 0; tries < 1; tries++) {              // 2를 1로. 볼품없지만 통과해요
            try { device.send(id); return Result.OPENED; }
            catch (TimeoutException noReply) { /* 다시 보내지 않아요 */ }
        }
        return device.lookup(id);
    }
    // #endregion
}
