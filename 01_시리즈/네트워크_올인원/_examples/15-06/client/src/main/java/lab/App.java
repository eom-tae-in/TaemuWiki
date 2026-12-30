package lab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/** 정비소 앱. /bikes를 열면 토큰이 없을 때 스프링이 허락을 받으러 보내요. */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    @Bean SecurityFilterChain chain(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(a -> a.anyRequest().permitAll())
            .oauth2Client(Customizer.withDefaults()).build();
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    String home() { return "<!doctype html><title>fix</title><h1>정비소</h1><a href=/bikes>자전거 불러오기</a>"; }

    @GetMapping("/bikes")
    String bikes(@RegisteredOAuth2AuthorizedClient("bikes") OAuth2AuthorizedClient shop) {
        return RestClient.create().get().uri("https://api.example.com/bikes")
            .headers(h -> h.setBearerAuth(shop.getAccessToken().getTokenValue()))
            .retrieve().body(String.class);
    }
}
