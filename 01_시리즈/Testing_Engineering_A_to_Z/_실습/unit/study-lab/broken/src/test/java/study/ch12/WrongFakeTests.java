package study.ch12;

import org.junit.jupiter.api.*;
import study.approval.*;
import study.unlock.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** 틀린 대역 셋. 이 대역을 쓰는 테스트는 초록색이어도 믿을 수 없어요. */
class WrongFakeTests {
    // #region anyid
    @Nested class 무엇을_물어도_열림 extends DeviceContract {
        @Override protected Device device() {
            return new Device() {
                @Override public void send(String command) {}
                @Override public Result lookup(String command) { return Result.OPENED; }   // 번호를 안 봐요
            };
        }
    }
    // #endregion

    // #region json
    /** 장치의 문서에는 필드 이름이 command_id예요. 우리 어댑터는 commandId로 보내요. */
    @Nested class 필드_이름 {
        @Test void 아무_JSON이나_받는_스텁() { sendTo(new DeviceServer(false, "command_id")); }
        @Test void 문서대로_확인하는_서버() { sendTo(new DeviceServer(true, "command_id")); }

        void sendTo(DeviceServer server) {
            try (server) {
                assertDoesNotThrow(() -> new HttpDevice(server.uri(), Duration.ofSeconds(1)).send("D1"));
            }
        }
    }
    // #endregion

    // #region list
    @Nested class 목록에_쌓기만_하는_저장소 extends StoreContract {
        @Override protected ApprovalStore store() {
            List<String> keys = new ArrayList<>();
            return new ApprovalStore() {
                @Override public void save(String key, String bike) { keys.add(key); }     // 중복을 안 봐요
                @Override public int count(String key) { return (int) keys.stream().filter(key::equals).count(); }
            };
        }
    }
    // #endregion
}
