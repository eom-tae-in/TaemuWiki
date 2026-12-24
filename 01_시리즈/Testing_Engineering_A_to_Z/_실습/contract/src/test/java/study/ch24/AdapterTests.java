package study.ch24;

import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.RegisterExtension;
import study.http.LockClient;
import study.http.LockClient.*;

import java.net.URI;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

/** 로컬 포트의 스텁으로 어댑터를 시험해요. {@code -Dbug=필드_이름이_틀림}처럼 결함을 켜요. */
class AdapterTests {
    static final Bug BUG = Bug.valueOf(System.getProperty("bug", "없음"));
    static final long USUAL = Long.getLong("usual", 10_000);

    // #region server
    // static이 아니라서 테스트마다 빈 포트에 새로 떠요
    @RegisterExtension WireMockExtension lock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort()).build();

    /** 보통은 넉넉히 기다려요. 짧은 제한은 그것을 시험할 때만 써요. */
    LockClient client() { return client(Duration.ofMillis(USUAL)); }
    LockClient client(Duration limit) {
        return new LockClient(URI.create(lock.baseUrl()), limit, BUG);
    }
    // #endregion

    // #region shape
    @Test void 약속한_모양으로_보낸다() throws Exception {
        lock.stubFor(post("/commands").willReturn(okJson("{\"result\":\"OPENED\"}")));

        client().send("D1");

        lock.verify(1, postRequestedFor(urlEqualTo("/commands"))
                .withHeader("Content-Type", equalTo("application/json"))
                .withRequestBody(equalToJson("""
                        {"commandId":"D1","action":"OPEN"}""")));
    }
    // #endregion

    // #region refused
    @Test void 거절은_거절로_읽는다() {
        lock.stubFor(post("/commands").willReturn(
                jsonResponse("{\"code\":\"LOW_BATTERY\"}", 409)));

        var refused = assertThrows(LockRefused.class, () -> client().send("D1"));
        assertEquals("409 {\"code\":\"LOW_BATTERY\"}", refused.getMessage());
    }
    // #endregion

    // #region slow
    @Test void 느리면_기다리다_만다() {
        lock.stubFor(post("/commands").willReturn(ok().withFixedDelay(9_000)));
        var hurried = client(Duration.ofMillis(300));

        assertTimeoutPreemptively(Duration.ofSeconds(3), () ->
                assertThrows(TimeoutException.class, () -> hurried.send("D1")));
    }
    // #endregion

    // #region cut
    @Test void 끊기면_모른다고_한다() {
        lock.stubFor(post("/commands").willReturn(
                aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));

        assertThrows(TimeoutException.class, () -> client().send("D1"));
    }
    // #endregion
}
