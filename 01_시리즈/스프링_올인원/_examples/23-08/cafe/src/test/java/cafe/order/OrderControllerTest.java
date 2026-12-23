package cafe.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import cafe.auth.ApiSecurityConfig;
import cafe.auth.SecurityProblemHandler;
import cafe.common.ConflictException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(OrderController.class)
@Import({ApiSecurityConfig.class, SecurityProblemHandler.class})
class OrderControllerTest {
    @Autowired MockMvcTester mvc;
    @MockitoBean OrderService orderService;
    @MockitoBean JwtDecoder jwtDecoder;

    private MvcTestResult post(String body) {
        return mvc.post().uri("/api/orders").with(jwt().jwt(token -> token.subject("1"))).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    @Test
    void 주문하면_201과_주소를_준다() {
        given(orderService.createOrder(1L, List.of(new OrderService.Item(2L, 3)))).willReturn(new OrderView(7L, "태인",
                OrderStatus.ORDERED, List.of(), 13_500, 1_000, 12_500, null, Instant.parse("2026-12-23T00:30:00Z")));

        assertThat(post("""
                {"lines":[{"menuId":2,"quantity":3}]}"""))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/orders/7")
                .bodyJson().isLenientlyEqualTo("""
                {"id":7,"status":"ORDERED","finalPrice":12500,"orderedAt":"2026-12-23T00:30:00Z"}""");
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource(delimiter = '|', textBlock = """
        {"lines":[]}                              | lines
        {"lines":[{"menuId":1,"quantity":0}]}     | lines[0].quantity
        {"lines":[{"quantity":1}]}                | lines[0].menuId
        """)
    void 틀린_칸의_이름을_알려_준다(String body, String field) {
        assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.errors[0].field").isEqualTo(field);
        verify(orderService, never()).createOrder(any(), any());
    }

    @Test
    void 출입증이_없으면_401이고_모양은_다른_오류와_같다() {
        assertThat(mvc.get().uri("/api/orders/7")).hasStatus(HttpStatus.UNAUTHORIZED)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON).containsHeader("WWW-Authenticate")
                .bodyJson().extractingPath("$.title").isEqualTo("로그인이 필요해요");
    }

    @Test
    void 재고가_모자라면_409와_이유를_준다() {
        given(orderService.createOrder(any(), any())).willThrow(new ConflictException("재고 부족: 카페라떼"));

        assertThat(post("""
                {"lines":[{"menuId":2,"quantity":3}]}"""))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.detail").isEqualTo("재고 부족: 카페라떼");
    }
}
