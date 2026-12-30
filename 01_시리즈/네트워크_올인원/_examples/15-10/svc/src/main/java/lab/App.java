package lab;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProvider;
import org.springframework.security.oauth2.client.TokenExchangeOAuth2AuthorizedClientProvider;
import org.springframework.security.oauth2.client.endpoint.RestClientTokenExchangeTokenResponseClient;
import org.springframework.security.oauth2.client.web.client.OAuth2ClientHttpRequestInterceptor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/** 안쪽의 서비스. NAME=bikes면 자전거, NAME=stock이면 재고예요. bikes가 stock을 불러요. */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Value("${NAME}") String name;

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/plain", "/up").permitAll()         // 헤더의 이름을 그대로 믿는 나쁜 본보기
                .requestMatchers("/stock").hasAuthority("SCOPE_stock.read")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()))   // 안쪽 토큰의 서명, aud, 만료를 봐요
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(c -> c.disable())
            .build();
    }

    @GetMapping("/up") String up() { return "ok"; }

    @GetMapping("/plain") String plain(@RequestHeader(name = "X-User", defaultValue = "이름 없음") String user) {
        return user + "님, 안녕하세요";
    }

    @GetMapping("/me") Map<String, Object> me(@AuthenticationPrincipal Jwt who) { return who(who); }

    @GetMapping("/stock") Map<String, Object> stock(@AuthenticationPrincipal Jwt who) {
        Map<String, Object> m = who(who); m.put("left", 7); return m;
    }

    /** 누구를 위해(sub), 누가 부르는지(act)를 모아요. */
    Map<String, Object> who(Jwt t) {
        Map<String, Object> m = new TreeMap<>(Map.of("server", name, "for", t.getSubject()));
        if (t.getClaim("act") instanceof Map<?, ?> act) m.put("by", act.get("sub"));
        return m;
    }

    // ---- 여기부터 bikes가 stock을 부르는 부분 ----

    /** 받은 토큰을 stock용 토큰으로 바꾸는 방법. audience에 받을 서비스의 이름을 적어요. */
    @Bean OAuth2AuthorizedClientProvider exchange() {
        var client = new RestClientTokenExchangeTokenResponseClient();
        client.addParametersConverter(r -> new LinkedMultiValueMap<>(
            Map.of("audience", List.of("stock"))));
        var provider = new TokenExchangeOAuth2AuthorizedClientProvider();
        provider.setAccessTokenResponseClient(client);
        return provider;
    }

    @Bean RestClient stockClient(OAuth2AuthorizedClientManager manager) {
        return RestClient.builder().baseUrl("http://stock:8080")
            .requestInterceptor(new OAuth2ClientHttpRequestInterceptor(manager)).build();
    }

    @Bean RestClient bare() { return RestClient.create("http://stock:8080"); }
}
