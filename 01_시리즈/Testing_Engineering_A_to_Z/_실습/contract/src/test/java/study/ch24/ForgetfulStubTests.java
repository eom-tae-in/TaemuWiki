package study.ch24;

import com.github.tomakehurst.wiremock.junit5.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.RegisterExtension;
import study.http.*;
import study.http.LockClient.Bug;
import study.unlock.*;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeoutException;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED;
import static org.junit.jupiter.api.Assertions.*;

/** 결함: 답이 없으면 같은 명령을 다시 보내요. 두 가지 가짜 서버가 이것을 만나요. */
class ForgetfulStubTests {
    // #region resend
    static Result resend(Device device, String command) throws TimeoutException {
        try { device.send(command); }
        catch (TimeoutException noReply) { device.send(command); }  // 결함: 또 보내요
        return Result.OPENED;
    }
    // #endregion

    @RegisterExtension static WireMockExtension stub = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();
    static LockClient client(URI uri) { return new LockClient(uri, Duration.ofSeconds(1), Bug.없음); }

    // #region stub
    @Test void 정해진_답만_하는_스텁() throws Exception {
        var slow = okJson("{\"result\":\"OPENED\"}").withFixedDelay(5_000);
        var fast = okJson("{\"result\":\"OPENED\"}");
        stub.stubFor(post("/commands").inScenario("답을 잃음")
                .whenScenarioStateIs(STARTED).willReturn(slow).willSetStateTo("다음"));
        stub.stubFor(post("/commands").inScenario("답을 잃음")
                .whenScenarioStateIs("다음").willReturn(fast));

        assertEquals(Result.OPENED, resend(client(URI.create(stub.baseUrl())), "D1"));
    }
    // #endregion

    // #region server
    @Test void 기억하는_서버() throws Exception {
        try (var lock = new LockServer(LockServer.Scene.LOST_KNOWN)) {
            assertThrows(TimeoutException.class, () -> resend(client(lock.uri()), "D1"));
            assertEquals(1, lock.effects, "문이 움직인 횟수");
        }
    }
    // #endregion
}
