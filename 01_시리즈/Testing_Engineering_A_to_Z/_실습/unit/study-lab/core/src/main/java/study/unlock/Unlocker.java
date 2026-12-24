package study.unlock;

import java.util.concurrent.TimeoutException;

// #region unlocker
/** 한 번만 보내요. 응답을 잃으면 같은 번호로 물어보고, 그래도 모르면 모른다고 답해요. */
public class Unlocker {
    private final Device device;

    public Unlocker(Device device) { this.device = device; }

    public Result open(String command) {
        try {
            device.send(command);
            return Result.OPENED;
        } catch (TimeoutException noReply) {
            return device.lookup(command);
        }
    }
}
// #endregion
