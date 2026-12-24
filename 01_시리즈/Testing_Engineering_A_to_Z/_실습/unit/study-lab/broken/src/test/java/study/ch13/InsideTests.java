package study.ch13;

import org.junit.jupiter.api.Test;
import study.unlock.*;
import study.unlock.FakeDevice.Scene;

import java.util.concurrent.TimeoutException;

import static org.mockito.Mockito.*;

/** 검사받는 객체의 안쪽 메서드까지 고정한 테스트예요. */
class InsideTests {
    // #region inside
    @Test void 응답이_없으면_afterNoReply를_부른다() {
        Opener opener = spy(new Opener(new FakeDevice(Scene.LOST_KNOWN)));

        opener.open("D1");

        verify(opener).afterNoReply("D1");            // 안쪽 메서드를 불렀는지만 봐요
    }
    // #endregion

    // #region opener
    /** -Dunlock=retry는 무턱대고 다시 보내고, helper는 안쪽 메서드를 쓰지 않게 정리한 구현이에요. */
    static class Opener {
        static final String MODE = System.getProperty("unlock", "right");
        final Device device;
        Opener(Device device) { this.device = device; }

        Result open(String command) {
            try {
                device.send(command);
                return Result.OPENED;
            } catch (TimeoutException noReply) {
                if (MODE.equals("retry")) sendAgain(command);
                return MODE.equals("helper") ? device.lookup(command) : afterNoReply(command);
            }
        }
        Result afterNoReply(String command) { return device.lookup(command); }
        void sendAgain(String command) { try { device.send(command); } catch (TimeoutException again) { } }
    }
    // #endregion
}
