package ch66;

import static kit.Kit.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;
import kit.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.*;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.*;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** 처음 설정을 외우지 않고 켜서 물어봐요. 서블릿(MVC)과 리액티브(WebFlux) 서버를 따로 켜요. */
public class Defaults {
    static final String PASSWORD = UUID.randomUUID().toString();
    static UserDetails person(String who, String role) { return User.withUsername(who).password("{noop}" + PASSWORD).roles(role).build(); }
    static String basic(String who) { return "Basic " + Base64.getEncoder().encodeToString((who + ":" + PASSWORD).getBytes()); }

    // ---- 1. MVC에서 기억하기 쉬운 답과 실제 ----
    @SpringBootConfiguration @EnableAutoConfiguration static class Bare { @RestController static class Home { @GetMapping("/open") String open() { return "ok"; } @PostMapping("/open") String post() { return "ok"; } } @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(person("u1", "USER")); } }
    // #region mine
    @SpringBootConfiguration @EnableAutoConfiguration
    static class Mine {
        @Bean SecurityFilterChain api(HttpSecurity http) throws Exception {
            return http.httpBasic(Customizer.withDefaults()).build();
        }                                    // 누가 무엇을 열 수 있는지 안 적었어요
        @RestController static class Home {
            @GetMapping("/open") String open() { return "ok"; }
            @GetMapping("/admin") @PreAuthorize("hasRole('ADMIN')")
            String admin() { return "ok"; }
        }
        // #endregion
        @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(person("u1", "USER")); }
    }
    @SpringBootConfiguration @EnableAutoConfiguration @EnableMethodSecurity static class MineWithMethods extends Mine { }

    // ---- 2. 문맥이 있는 곳 ----
    @Service static class Work {
        @PreAuthorize("hasRole('ADMIN')") public Mono<String> onlyAdmin() { return Mono.just("ok"); }
        @PreAuthorize("hasRole('ADMIN')") public String plain() { return "ok"; }
    }
    static class Look {
        // #region look
        /** 스레드에 붙은 상자를 봐요. MVC에서 쓰던 방법이에요. */
        static String thread() {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            return a == null ? "비어 있음" : a.getName();
        }
        /** 이 일의 흐름에 실린 상자를 봐요. WebFlux의 방법이에요. */
        static Mono<String> flow() {
            return ReactiveSecurityContextHolder.getContext()
                    .map(c -> c.getAuthentication().getName())
                    .defaultIfEmpty("비어 있음");
        }
        // #endregion
    }
    static final ExecutorService POOL = Executors.newFixedThreadPool(2, r -> { var t = new Thread(r); t.setDaemon(true); return t; });
    @SpringBootConfiguration @EnableAutoConfiguration @EnableMethodSecurity @Import(Work.class) static class Servlet {
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.authorizeHttpRequests(a -> a.anyRequest().authenticated()).httpBasic(Customizer.withDefaults()).build(); }
        @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(person("u1", "USER")); }
        @RestController static class Home {
            @GetMapping("/thread") String thread() { return Look.thread(); }
            @GetMapping("/later") Callable<String> later() { return Look::thread; }
            @GetMapping("/pool") String pool() throws Exception { return POOL.submit(Look::thread).get(); }
        }
    }
    @SpringBootConfiguration @EnableAutoConfiguration @EnableWebFluxSecurity @Import({Work.class, ReactiveHome.class}) static class Reactive {
        // #region reactive
        @Bean SecurityWebFilterChain door(ServerHttpSecurity http) {
            return http.authorizeExchange(a -> a.anyExchange().authenticated())
                    .httpBasic(Customizer.withDefaults()).build();
        }
        // #endregion
        @Bean org.springframework.security.core.userdetails.ReactiveUserDetailsService people() { return new MapReactiveUserDetailsService(person("u1", "USER")); }
    }
    @RestController static class ReactiveHome {
        final Work work; ReactiveHome(Work w) { work = w; }
        @GetMapping("/thread") Mono<String> thread() { return Mono.fromCallable(Look::thread); }
        @GetMapping("/flow") Mono<String> flow() { return Look.flow(); }
        @GetMapping("/hop") Mono<String> hop() { return Mono.just(1).publishOn(Schedulers.boundedElastic()).flatMap(x -> Look.flow()); }
        // #region lost
        @GetMapping("/lost")
        Mono<String> lost() {
            Look.flow().subscribe(name -> LOST = name);   // 따로 시작한 일
            return Mono.just("ok");
        }
        // #endregion
        @GetMapping("/admin") Mono<String> admin() { return work.onlyAdmin(); }
        @GetMapping("/plain") Mono<String> plain() { return Mono.fromCallable(work::plain); }
    }
    static volatile String LOST = "";
    @SpringBootConfiguration @EnableAutoConfiguration @EnableWebFluxSecurity @EnableReactiveMethodSecurity @Import({Work.class, ReactiveHome.class}) static class ReactiveMethods extends Reactive { }
    @SpringBootConfiguration @EnableAutoConfiguration @EnableWebFluxSecurity @EnableMethodSecurity @Import({Work.class, ReactiveHome.class}) static class ReactiveWrong extends Reactive { }

    static Web.Server reactive(Class<?> app) {
        var c = new SpringApplicationBuilder(app).web(WebApplicationType.REACTIVE).registerShutdownHook(false).properties("server.port=0", "server.address=127.0.0.1", "spring.main.banner-mode=off", "logging.level.root=OFF").run();
        return new Web.Server(c, Integer.parseInt(c.getEnvironment().getProperty("local.server.port")));
    }

    // #region facts
    /** 켜진 서버에서 읽은 처음 설정. 저장해 두고 버전을 올린 뒤 견줘요. */
    static Map<String, String> facts(Web.Server s) {
        var out = new TreeMap<String, String>();
        var chains = s.get(FilterChainProxy.class).getFilterChains();
        for (int i = 0; i < chains.size(); i++)
            out.put("문 " + (i + 1) + "의 필터", chains.get(i).getFilters().stream()
                    .map(f -> f.getClass().getSimpleName().replace("Filter", ""))
                    .collect(Collectors.joining(" ")));
        var reply = s.caller().get("/open");
        for (String h : reply.raw().headers().map().keySet())
            if (h.matches("(?i)x-.*|cache-control|strict-.*|content-security.*"))
                out.put("머리글 " + h.toLowerCase(), reply.header(h));
        return out;
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        int[] w = {48, 10, 24};
        row(w, "MVC: 물어본 것", "기억", "실제");
        try (var s = Web.start(new Class<?>[]{Bare.class}, "server.servlet.session.cookie.name=S")) {
            var c = s.caller(); row(w, "아무것도 안 적으면 /open은", "열림", c.get("/open").status() + " 막힘");
            String seen = "" + s.caller().send("POST", "/open", null, "Authorization", basic("u1")).status(); try (var t = Web.start(new Class<?>[]{Bare.class}, "spring.security.filter.dispatcher-types=request")) { row(w, "로그인한 u1의 POST는", "200", seen + " (원래 " + t.caller().send("POST", "/open", null, "Authorization", basic("u1")).status() + ")"); }
            var login = s.caller(); String page = login.get("/login").body(); String csrf = page.replaceAll("(?s).*name=\"_csrf\"[^>]*value=\"([^\"]+)\".*", "$1"); var in = login.post("/login", Map.of("username", "u1", "password", PASSWORD, "_csrf", csrf)); String cookie = in.header("Set-Cookie").toLowerCase();
            row(w, "세션 쿠키의 HttpOnly", "있음", cookie.contains("httponly") ? "있음" : "없음"); row(w, "세션 쿠키의 Secure (http로 온 요청)", "있음", cookie.contains("secure") ? "있음" : "없음"); row(w, "세션 쿠키의 SameSite", "Lax", cookie.contains("samesite") ? cookie.replaceAll(".*samesite=(\\w+).*", "$1") : "안 적음");
            row(w, "HSTS 머리글 (http로 온 요청)", "있음", c.get("/open").header("Strict-Transport-Security").isEmpty() ? "없음" : "있음");
            row(w, "CSP 머리글", "있음", c.get("/open").header("Content-Security-Policy").isEmpty() ? "없음" : "있음");
        }
        row(w, "새로 저장하는 비밀번호의 방식", "SHA-256", PasswordEncoderFactories.createDelegatingPasswordEncoder().encode(PASSWORD).replaceAll("(\\{\\w+\\}).*", "$1"));
        try (var s = Web.start(Mine.class)) {
            row(w, "내 사슬에 규칙을 안 적으면 로그인 없이 /open은", "막힘", s.caller().get("/open").status() + " 열림");
            row(w, "@PreAuthorize만 적은 /admin을 로그인 없이", "막힘", s.caller().get("/admin").status() + " 열림");
        }
        try (var s = Web.start(MineWithMethods.class)) { row(w, "  @EnableMethodSecurity를 더하면", "막힘", s.caller().get("/admin").status() + " 막힘"); }

        int[] v = {44, 14, 14}; say(""); row(v, "u1이 로그인한 요청에서 '지금 누구?'", "MVC", "WebFlux");
        try (var m = Web.start(Servlet.class); var r = reactive(Reactive.class)) {
            var a = m.caller(); var b = r.caller(); String h = basic("u1"); java.util.function.BiFunction<Web.Caller, String, String> ask = (c, p) -> { var x = c.get(p, "Authorization", h); return x.status() == 200 ? x.body() : "" + x.status(); };
            row(v, "SecurityContextHolder", ask.apply(a, "/thread"), ask.apply(b, "/thread")); row(v, "ReactiveSecurityContextHolder", "-", ask.apply(b, "/flow"));
            row(v, "다른 스레드로 넘어간 뒤", ask.apply(a, "/pool"), ask.apply(b, "/hop")); row(v, "Callable을 돌려줌", ask.apply(a, "/later"), "-"); b.get("/lost", "Authorization", h); nap(200); row(v, "흐름 밖에서 따로 시작한 일(subscribe)", "-", LOST);
        }
        say(""); row(v, "WebFlux에서 u1이 관리자 메서드를", "Mono", "보통 값");
        for (var app : new LinkedHashMap<String, Class<?>>(Map.of()) {{ put("메서드 보안을 안 켬", Reactive.class); put("@EnableMethodSecurity (서블릿용)", ReactiveWrong.class); put("@EnableReactiveMethodSecurity", ReactiveMethods.class); }}.entrySet())
            try (var r = reactive(app.getValue())) { row(v, app.getKey(), r.caller().get("/admin", "Authorization", basic("u1")).status(), r.caller().get("/plain", "Authorization", basic("u1")).status()); }

        Map<String, String> before, after; try (var s = Web.start(Servlet.class)) { before = facts(s); } try (var s = Web.start(Changed.class)) { after = facts(s); }
        say(""); say("처음 설정에서 적어 둔 사실 %d가지", before.size()); say("  필터 %d개, 머리글 %d개", before.get("문 1의 필터").split(" ").length, before.size() - 1); say("누가 설정 한 줄을 바꾼 뒤 달라진 것");
        for (String k : new TreeSet<>(Stream.concat(before.keySet().stream(), after.keySet().stream()).toList())) if (!Objects.equals(before.get(k), after.get(k))) { var x = new ArrayList<>(List.of(before.getOrDefault(k, "").split(" "))); x.removeAll(List.of(after.getOrDefault(k, "").split(" "))); say("  %s: 빠진 것 %s", k, String.join(" ", x)); }
        System.exit(0);
    }
    @SpringBootConfiguration @EnableAutoConfiguration static class Changed { @Bean SecurityFilterChain door(HttpSecurity http) throws Exception { return http.csrf(c -> c.disable()).headers(h -> h.frameOptions(f -> f.disable())).authorizeHttpRequests(a -> a.anyRequest().authenticated()).httpBasic(Customizer.withDefaults()).build(); } @Bean UserDetailsService people() { return new InMemoryUserDetailsManager(person("u1", "USER")); } }
}
