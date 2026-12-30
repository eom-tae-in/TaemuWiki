package lab;

import java.security.Principal;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.restclient.autoconfigure.RestClientSsl;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@SpringBootApplication
@RestController
public class App {
    private final RestClient partner;

    App(RestClient.Builder builder, RestClientSsl ssl) {
        this.partner = builder.apply(ssl.fromBundle("call")).build();      // call 묶음의 인증서를 내밀어요
    }

    /** 누가 불렀는지 돌려줘요. 인증서를 안 냈으면 null이에요 */
    @GetMapping("/")
    String who(HttpServletRequest request) {
        var chain = (java.security.cert.X509Certificate[]) request.getAttribute("jakarta.servlet.request.X509Certificate");
        return "부른 쪽: " + (chain == null ? null : chain[0].getSubjectX500Principal()) + ", https: " + request.isSecure() + "\n";
    }

    /** 다른 서버를 내 인증서로 불러요.  /call?url=https://api.example.com/ */
    @GetMapping("/call")
    String call(@RequestParam String url) {
        return partner.get().uri(url).retrieve().body(String.class);
    }

    public static void main(String[] args) { SpringApplication.run(App.class, args); }
}
