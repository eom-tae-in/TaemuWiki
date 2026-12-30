package lab;

import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.Callable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.client.*;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.client.*;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.registry.ImportHttpServices;

/** 같은 자전거를 여러 클라이언트로 물어봐요.  java -jar app.jar [wire|vars] */
@SpringBootApplication
@ImportHttpServices(group = "bikes", types = App.Bikes.class)
public class App implements CommandLineRunner {
    record Bike(int id, String name) { }
    interface Bikes { @GetExchange("/{path}") Bike get(@PathVariable String path); @GetExchange("/bikes/{id}") Bike bike(@PathVariable int id); }

    @Autowired RestClient.Builder rest; @Autowired WebClient.Builder web; @Autowired Bikes bikes;
    static final String BASE = "http://127.0.0.1:8081";

    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    interface Ask { Object get(String path) throws Exception; }

    @Override public void run(String... args) throws Exception {
        Desk.open(); boolean wire = List.of(args).contains("wire"); var all = new LinkedHashMap<String, Ask>();
        var jdk = HttpClient.newHttpClient(); var boot = rest.baseUrl(BASE).build(); var plain = RestClient.create(BASE); var flux = web.baseUrl(BASE).build();
        var old = new RestTemplate(new SimpleClientHttpRequestFactory()); var oldJdk = new RestTemplate(new JdkClientHttpRequestFactory());
        all.put("Java HttpClient", p -> { var r = jdk.send(HttpRequest.newBuilder(URI.create(BASE + p)).build(), HttpResponse.BodyHandlers.ofString()); return r.statusCode() + " " + r.body(); });
        all.put("RestTemplate", p -> old.getForObject(BASE + p, Bike.class));
        all.put("RestClient.create()", p -> plain.get().uri(p).retrieve().body(Bike.class));
        all.put("RestClient(Boot)", p -> boot.get().uri(p).retrieve().body(Bike.class));
        all.put("WebClient", p -> flux.get().uri(p).retrieve().bodyToMono(Bike.class).block());
        all.put("HTTP Interface", p -> p.startsWith("/bikes/") ? bikes.bike(123) : bikes.get(p.substring(1)));
        if (List.of(args).contains("vars")) {                                                    // 사용자가 적은 값을 주소에 넣어요
            String typed = "1/../../admin?all=true";
            boot.get().uri("/bikes/" + typed).retrieve().body(Bike.class); System.out.println("이어 붙임   " + Desk.last.lines().findFirst().get());
            boot.get().uri("/bikes/{id}", typed).retrieve().body(Bike.class); System.out.println("자리에 넣음 " + Desk.last.lines().findFirst().get()); System.exit(0);
        }
        for (var e : all.entrySet()) {
            var ask = e.getValue(); String ok = say(ask, "/bikes/123"), sent = Desk.last;
            System.out.println("== " + e.getKey());
            if (wire) System.out.println(sent.indent(3).stripTrailing());
            else System.out.printf("   200: %s%n   404: %s%n   302: %s%n", ok, say(ask, "/none"), say(ask, "/moved"));
        }
        System.exit(0);
    }
    static String say(Ask a, String path) { try { return String.valueOf(a.get(path)); } catch (Exception e) { return "예외 " + e.getClass().getSimpleName(); } }
}
