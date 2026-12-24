package study.ch24;

import com.github.tomakehurst.wiremock.junit5.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.RegisterExtension;
import study.http.LockClient;
import study.unlock.*;

import java.net.URI;
import java.time.Duration;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

/** 결함을 놓치는 두 방법. 인터페이스 대역은 어댑터를 지나지 않고, 느슨한 스텁은 무엇을 받아도 성공해요. */
class LooseTests {
    // #region face
    @Test void 인터페이스_대역으로() {
        Device always = new Device() {
            public void send(String command) {}
            public Result lookup(String command) { return Result.OPENED; }
        };
        assertEquals(Result.OPENED, new Unlocker(always).open("D1"));
    }
    // #endregion

    @RegisterExtension static WireMockExtension lock = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();
    // #region loose
    @Test void 무엇이든_성공시키는_스텁으로() {
        lock.stubFor(any(anyUrl()).willReturn(okJson("{\"result\":\"OPENED\"}")));

        var client = new LockClient(URI.create(lock.baseUrl()),
                Duration.ofSeconds(10), AdapterTests.BUG);
        assertEquals(Result.OPENED, new Unlocker(client).open("D1"));
    }
    // #endregion
}
