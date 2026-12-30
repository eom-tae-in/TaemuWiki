package lab;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.springframework.security.oauth2.client.web.client.RequestAttributeClientRegistrationIdResolver.clientRegistrationId;

/** 자전거 서비스가 재고 서비스(stock)를 부르는 두 방법. */
@RestController
class Bikes {
    final RestClient stockClient, bare;
    Bikes(RestClient stockClient, RestClient bare) { this.stockClient = stockClient; this.bare = bare; }

    /** 받은 토큰을 stock용으로 바꿔서 불러요. */
    @GetMapping("/bikes") String bikes() {
        return "bikes가 받은 답: " + stockClient.get().uri("/stock")
            .attributes(clientRegistrationId("stock")).retrieve().body(String.class);
    }

    /** 받은 토큰을 그대로 넘기면 어떻게 되는지 봐요. */
    @GetMapping("/bikes/as-is") String asIs(@RequestHeader("Authorization") String token) {
        try {
            return "bikes가 받은 답: " + bare.get().uri("/stock").header("Authorization", token).retrieve().body(String.class);
        } catch (HttpClientErrorException e) {
            return "bikes가 받은 답: " + e.getStatusCode().value() + " " + e.getResponseHeaders().getFirst("WWW-Authenticate");
        }
    }
}
