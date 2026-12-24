package study.ch12;

import org.junit.jupiter.api.Test;
import study.unlock.FakeDevice;
import study.unlock.FakeDevice.Scene;
import study.unlock.Result;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OnlyAnswerTests {
    // #region answer
    @Test void 응답을_잃어도_기록을_찾으면_열림이다() {
        var device = new FakeDevice(Scene.LOST_KNOWN);

        assertEquals(Result.OPENED, UnlockerUnderTest.open(device, "D1"));   // 답만 물어요
    }
    // #endregion
}
