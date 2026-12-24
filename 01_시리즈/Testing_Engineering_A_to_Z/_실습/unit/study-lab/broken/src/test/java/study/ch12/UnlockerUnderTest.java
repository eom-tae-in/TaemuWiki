package study.ch12;

import study.unlock.*;

import java.util.concurrent.TimeoutException;

/** 검사받는 쪽을 바꿔 끼우는 스위치. -Dunlock=retry는 응답이 없으면 무턱대고 다시 보내는 구현이에요. */
public class UnlockerUnderTest {
    public static Result open(Device device, String command) {
        return switch (System.getProperty("unlock", "right")) {
            case "retry" -> blindRetry(device, command);
            case "wrongid" -> wrongId(device, command);
            case "helper" -> new Extracted(device).open(command);
            default -> new Unlocker(device).open(command);
        };
    }

    // #region retry
    static Result blindRetry(Device device, String command) {
        try {
            device.send(command);
            return Result.OPENED;
        } catch (TimeoutException noReply) {
            try {
                device.send(command);              // 도착했는지 모르는 채로 한 번 더 보내요
                return Result.OPENED;
            } catch (TimeoutException again) {
                return device.lookup(command);
            }
        }
    }
    // #endregion

    // #region wrongid
    static Result wrongId(Device device, String command) {
        try {
            device.send(command);
            return Result.OPENED;
        } catch (TimeoutException noReply) {
            return device.lookup("R1");            // 명령 번호가 아니라 대여 번호로 물었어요
        }
    }
    // #endregion

    // #region extracted
    /** 하는 일은 같고, 물어보는 부분만 메서드로 뽑았어요. */
    static class Extracted {
        private final Device device;
        Extracted(Device device) { this.device = device; }

        Result open(String command) {
            try {
                device.send(command);
                return Result.OPENED;
            } catch (TimeoutException noReply) {
                return afterNoReply(command);
            }
        }
        private Result afterNoReply(String command) { return device.lookup(command); }
    }
    // #endregion
}
