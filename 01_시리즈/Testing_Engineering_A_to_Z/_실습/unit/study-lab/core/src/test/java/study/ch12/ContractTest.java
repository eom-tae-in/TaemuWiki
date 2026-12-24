package study.ch12;

import org.junit.jupiter.api.*;
import study.unlock.*;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;

/** 같은 약속 둘을 메모리 대역과 HTTP 어댑터에 돌려요. */
class ContractTest {
    // #region run
    @Nested class 메모리_대역 extends DeviceContract {
        @Override protected Device device() { return new MemoryDevice(); }
    }

    @Nested class HTTP_어댑터 extends DeviceContract {
        DeviceServer server = new DeviceServer(true, "commandId");
        @Override protected Device device() {
            return new HttpDevice(server.uri(), Duration.ofSeconds(1));
        }
        @AfterEach void stop() { server.close(); }
    }
    // #endregion

    /** 받은 명령을 기억하는 가장 작은 대역. */
    static class MemoryDevice implements Device {
        final Set<String> known = new HashSet<>();
        @Override public void send(String command) { known.add(command); }
        @Override public Result lookup(String command) { return known.contains(command) ? Result.OPENED : Result.PENDING; }
    }
}
