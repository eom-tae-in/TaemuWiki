package cafe.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LeavingServerTest {
    private final LeavingServer server = new LeavingServer(Duration.ZERO);

    @Test
    void 퇴근할_때만_다음에는_새로_연결하라고_말한다() throws Exception {
        server.start();
        assertThat(connectionHeader()).isNull();

        server.stop();
        assertThat(connectionHeader()).isEqualTo("close");
        assertThat(server.isRunning()).isFalse();
    }

    private Object connectionHeader() throws Exception {
        var response = new MockHttpServletResponse();
        server.doFilter(new MockHttpServletRequest(), response, new MockFilterChain());
        return response.getHeader("Connection");
    }
}
