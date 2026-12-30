package lab;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

// 한 프로그램을 이름만 바꿔 bike로도, rental로도 켜요
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] a) { SpringApplication.run(App.class, a); }

    @Bean @LoadBalanced static RestClient.Builder lb() { return RestClient.builder(); }

    final RestClient http; final DiscoveryClient book;
    App(@LoadBalanced RestClient.Builder b, DiscoveryClient book) { http = b.build(); this.book = book; }

    @Value("${me:}") String me;
    @GetMapping("/bikes/{id}") String bike(@PathVariable int id) { return me + "가 답함"; }
    @GetMapping("/rent/{id}") String rent(@PathVariable int id) {
        try { return http.get().uri("http://bike/bikes/{id}", id).retrieve().body(String.class); }   // bike는 이름이에요
        catch (ResourceAccessException e) { return "실패: " + e.getMostSpecificCause(); }
        catch (IllegalStateException e) { return "실패: " + e.getMessage(); }
    }
    @GetMapping("/book") Object book() {
        return book.getInstances("bike").stream().map(i -> i.getHost() + ":" + i.getPort()).sorted().toList();
    }
}
