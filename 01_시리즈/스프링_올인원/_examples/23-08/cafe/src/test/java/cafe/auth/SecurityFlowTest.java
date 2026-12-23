package cafe.auth;

import static org.assertj.core.api.Assertions.assertThat;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.member.MemberView;
import cafe.member.Role;
import cafe.menu.MenuView;
import cafe.order.OrderView;
import cafe.support.Browser;
import cafe.support.FakeKakao;
import cafe.support.IntegrationTest;
import cafe.support.TestData;
import java.util.List;
import com.nimbusds.jose.jwk.JWKSet;
import java.text.ParseException;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

@IntegrationTest
class SecurityFlowTest {
    @Autowired RestTestClient client;
    @Autowired TestData data;
    @Autowired FakeKakao kakao;
    @Autowired JsonMapper json;
    @Autowired RequestMappingHandlerMapping requestMappingHandlerMapping;
    @LocalServerPort int port;

    @Test
    void 가입하고_로그인하면_출입증을_받는다() {
        String loginId = data.name("tester");
        MemberView joined = post("/api/members", null, Map.of("loginId", loginId, "password", "p@ssw0rd!", "name", "새손님", "role", "OWNER"))
                .expectStatus().isCreated().expectBody(MemberView.class).returnResult().getResponseBody();
        assertThat(joined.role()).isEqualTo(Role.CUSTOMER);              // role을 보내도 소용없어요

        Browser browser = new Browser(port);
        assertThat(browser.login(loginId, "틀린비번")).isEqualTo("/login");
        assertThat(browser.login(loginId, "p@ssw0rd!")).isEqualTo("/");

        assertThat(me(browser)).isEqualTo(joined);
        assertThat(browser.tokenWithoutCsrf().statusCode()).isEqualTo(403);
        assertThat(new Browser(port).token().statusCode()).isEqualTo(401);
    }

    @Test
    void 카카오로_다시_와도_같은_회원이다() {
        kakao.nextUser(1001, "라이언");
        Browser first = new Browser(port);
        assertThat(first.loginWithKakao()).isEqualTo("/");
        MemberView ryan = me(first);
        assertThat(ryan.name()).isEqualTo("라이언");

        kakao.nextUser(1001, "춘식이");                                  // 별명을 바꿔도 회원번호가 같으면 같은 사람
        Browser second = new Browser(port);
        second.loginWithKakao();
        assertThat(me(second).id()).isEqualTo(ryan.id());

        kakao.nextUser(1002, null);                                      // 별명 제공에 동의하지 않은 손님
        Browser other = new Browser(port);
        other.loginWithKakao();
        assertThat(me(other).name()).isEqualTo("카카오 손님");
    }

    @Test
    void 남의_주문은_없는_주문과_똑같이_보인다() {
        Member mine = data.member(Grade.BASIC);
        Member stranger = data.member(Grade.BASIC);
        MenuView menu = data.menu(4_500, 5);
        Long id = post("/api/orders", data.bearer(mine), Map.of("lines", List.of(Map.of("menuId", menu.id(), "quantity", 2))))
                .expectStatus().isCreated().expectBody(OrderView.class).returnResult().getResponseBody().id();

        get("/api/orders/" + id, data.bearer(stranger)).expectStatus().isNotFound();
        post("/api/orders/" + id + "/cancel", data.bearer(stranger), Map.of()).expectStatus().isNotFound();
        assertThat(data.stockOf(menu)).isEqualTo(3);                     // 남이 취소하지 못했어요
        get("/api/orders/" + id, data.bearer(mine)).expectStatus().isOk();
    }

    @Test
    void 메뉴를_올리고_모든_주문을_보는_건_점주만() {
        String customer = data.bearer(data.member(Grade.VIP));
        String owner = data.bearer(data.owner());
        Object menu = Map.of("name", data.name("신메뉴"), "price", 6_000, "stock", 10);

        post("/api/menus", customer, menu).expectStatus().isForbidden();
        post("/api/menus", owner, menu).expectStatus().isCreated();
        get("/api/orders/all", customer).expectStatus().isForbidden();
        get("/api/orders/all", owner).expectStatus().isOk();
    }

    /** 새 주소를 만들면 저절로 여기에 들어와요. 열어 두려면 이 목록에 적어야 해요. */
    @Test
    void 나눠_주는_열쇠에는_개인_키의_조각이_없다() throws ParseException {
        String body = get("/oauth2/jwks", "").expectStatus().isOk().expectBody(String.class).returnResult().getResponseBody();

        assertThat(JWKSet.parse(body).getKeys()).singleElement().matches(key -> !key.isPrivate());
    }

    @Test
    void 출입증_없이_열리는_주소는_이것뿐이다() {
        Set<String> open = requestMappingHandlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream().filter(path -> path.startsWith("/api/"))
                        .flatMap(path -> info.getMethodsCondition().getMethods().stream().map(method -> method + " " + path)))
                .filter(endpoint -> statusWithoutToken(endpoint) != 401)
                .collect(Collectors.toSet());

        assertThat(open).containsExactlyInAnyOrder("GET /api/menus", "GET /api/menus/{id}", "POST /api/members");
    }

    private int statusWithoutToken(String endpoint) {
        String[] parts = endpoint.split(" ");
        return client.method(HttpMethod.valueOf(parts[0])).uri(parts[1].replaceAll("\\{[^}]+}", "1"))
                .exchange().returnResult().getStatus().value();
    }

    private MemberView me(Browser browser) {
        String token = json.readTree(browser.token().body()).get("accessToken").asString();
        return get("/api/members/me", "Bearer " + token).expectStatus().isOk()
                .expectBody(MemberView.class).returnResult().getResponseBody();
    }

    private RestTestClient.ResponseSpec get(String path, String bearer) {
        return client.get().uri(path).header(HttpHeaders.AUTHORIZATION, bearer).exchange();
    }

    private RestTestClient.ResponseSpec post(String path, String bearer, Object body) {
        return client.post().uri(path).headers(h -> { if (bearer != null) h.set(HttpHeaders.AUTHORIZATION, bearer); })
                .contentType(MediaType.APPLICATION_JSON).body(body).exchange();
    }
}
