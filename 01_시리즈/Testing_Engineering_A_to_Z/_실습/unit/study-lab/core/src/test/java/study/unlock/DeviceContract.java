package study.unlock;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region contract
/** 대역이든 진짜 어댑터든 똑같이 지켜야 하는 약속이에요. 만드는 방법만 각자 채워요. */
public abstract class DeviceContract {
    protected abstract Device device();

    @Test void 보낸_명령은_열림으로_찾아진다() throws Exception {
        Device device = device();
        device.send("D1");
        assertEquals(Result.OPENED, device.lookup("D1"));
    }
    @Test void 보내지_않은_명령은_모름이다() throws Exception {
        Device device = device();
        device.send("D1");
        assertEquals(Result.PENDING, device.lookup("D2"));
    }
}
// #endregion
