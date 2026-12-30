package modutta.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.assertj.*;
import org.springframework.web.bind.annotation.*;

/** 신분증 없이 들어올 틈이 있는지 봐요. DB 없이 돌아요. */
class AuthFilterTest {
    @RestController static class Any {
        @GetMapping("/v1/who") String who(Caller who) { return who.user(); }
        @GetMapping("/actuator/health") String health() { return "UP"; }
    }
    private final AuthFilter filter = new AuthFilter(new AuthFilter.Tokens(Map.of("good", "A:U1:RIDER")));
    private final MockMvcTester http = MockMvcTester.of(List.of(new Any()), b -> b.addFilters(filter).setCustomArgumentResolvers(filter).build());

    @ParameterizedTest @ValueSource(strings = {"/v1/who", "/%761/who", "/v%31/who", "/v1;x=1/who", "/nothing"})
    void 주소를_바꿔_적어도_신분증이_없으면_401(String path) {
        assertThat(get(http, path, null).getResponse().getStatus()).isEqualTo(401);
    }
    @ParameterizedTest @ValueSource(strings = {"/v1/who", "/%761/who"})
    void 신분증이_있으면_누구인지_알아요(String path) { assertThat(get(http, path, "good")).hasStatusOk().hasBodyTextEqualTo("U1"); }

    @Test void 열어_둔_주소는_신분증을_안_봐요() { assertThat(get(http, "/actuator/health", null)).hasStatusOk(); }

    @Test void 필터를_빠져나와도_매개변수에서_막아요() {
        var noFilter = MockMvcTester.of(List.of(new Any()), b -> b.setCustomArgumentResolvers(filter).setControllerAdvice(new Problem.Handler()).build());
        assertThat(get(noFilter, "/v1/who", null).getResponse().getStatus()).isEqualTo(401);
    }

    private static MvcTestResult get(MockMvcTester http, String path, String token) {
        var q = http.get().uri(URI.create(path));
        return (token == null ? q : q.header("Authorization", "Bearer " + token)).exchange();
    }
}
