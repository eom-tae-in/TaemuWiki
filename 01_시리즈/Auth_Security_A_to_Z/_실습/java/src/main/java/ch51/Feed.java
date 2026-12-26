package ch51;

import static kit.Kit.*;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import kit.Boot;
import kit.Web;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import ride.*;

/** 서버가 한 방향으로 보내는 소식(SSE). 보낼 때마다 확인하고, 기한이 되면 닫고, 끊긴 동안의 것을 다시 줘요. */
public class Feed {
    static final Set<String> MEMBERS = ConcurrentHashMap.newKeySet();
    record News(long no, String region, String text) { }
    /** 열린 구독 하나. */
    record Sub(SseEmitter out, String who, String region, Instant until) { }

    @Boot @Import({Keys.class, ErrorDoor.class, Streams.class}) static class App {
        static Path logs; static { try { logs = Files.createTempDirectory("as-log"); } catch (IOException e) { throw new UncheckedIOException(e); } }
        @Bean WebServerFactoryCustomizer<TomcatServletWebServerFactory> accessLog() { return f -> { var v = new org.apache.catalina.valves.AccessLogValve(); v.setDirectory(logs.toString()); v.setPattern("common"); v.setBuffered(false); v.setPrefix("access"); f.addContextValves(v); }; }
        @Bean SecurityFilterChain door(HttpSecurity http) throws Exception {
            var where = new DefaultBearerTokenResolver(); where.setAllowUriQueryParameter(true);          // 깨 보려고 켰어요
            return http.csrf(c -> c.disable()).authorizeHttpRequests(a -> a.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ASYNC).permitAll().anyRequest().authenticated()).oauth2ResourceServer(r -> r.bearerTokenResolver(where).jwt(j -> { })).build();
        }
    }
    static boolean guard;

    @RestController static class Streams {
        final List<Sub> open = new CopyOnWriteArrayList<>(); final List<News> kept = new CopyOnWriteArrayList<>(); final ScheduledExecutorService clock = Executors.newSingleThreadScheduledExecutor(); long next = 1;

        // #region open
        @GetMapping(path = "/feed/{region}", produces = "text/event-stream")
        SseEmitter open(@PathVariable String region, @AuthenticationPrincipal Jwt token,
                        @RequestHeader(name = "Last-Event-ID",
                                defaultValue = "0") long last) {
            var sub = new Sub(new SseEmitter(0L), token.getSubject(), region,
                    token.getExpiresAt());
            if (!may(sub)) throw new NotHere();
            kept.stream().filter(n -> n.no() > last && n.region().equals(region))
                    .forEach(n -> send(sub, n));                  // 끊긴 동안의 소식
            hello(sub);                                           // 첫 줄을 바로 보내요
            open.add(sub);
            sub.out().onCompletion(() -> open.remove(sub));
            if (guard) clock.schedule(() -> sub.out().complete(),
                    Duration.between(Instant.now(), sub.until()).toMillis(),
                    TimeUnit.MILLISECONDS);                       // 기한이 되면 닫아요
            return sub.out();
        }
        void publish(String region, String text) {
            var n = new News(next++, region, text);
            kept.add(n);
            for (Sub s : open) if (s.region().equals(region)) {
                if (!guard || may(s)) send(s, n);                 // 보낼 때마다
                else s.out().complete();
            }
        }
        // #endregion
        boolean may(Sub s) { return MEMBERS.contains(s.who() + ":" + s.region()) && (!guard || Instant.now().isBefore(s.until())); }
        void hello(Sub s) { try { s.out().send(SseEmitter.event().comment("ok")); } catch (IOException gone) { } }
        void send(Sub s, News n) { try { s.out().send(SseEmitter.event().id("" + n.no()).data(n.text())); } catch (Exception gone) { open.remove(s); } }
    }
    @ResponseStatus(org.springframework.http.HttpStatus.NOT_FOUND) static class NotHere extends RuntimeException { }

    /** 화면 하나. 받은 번호를 적어 두고, 끊기면 마지막 번호를 들고 다시 와요. */
    static final class Screen {
        final List<String> got = new CopyOnWriteArrayList<>(); volatile boolean open; volatile String last = "0"; int status;
        Screen connect(String token) throws Exception {
            var con = (HttpURLConnection) URI.create(server.url("/feed/A")).toURL().openConnection(Proxy.NO_PROXY); con.setRequestProperty("Authorization", "Bearer " + token); con.setRequestProperty("Accept", "text/event-stream"); con.setRequestProperty("Last-Event-ID", last); status = con.getResponseCode(); if (status != 200) return this;
            var in = new BufferedReader(new InputStreamReader(con.getInputStream())); open = true;
            Thread.ofPlatform().daemon().start(() -> { try { for (String l; (l = in.readLine()) != null; ) { if (l.startsWith("id:")) last = l.substring(3); if (l.startsWith("data:")) got.add(l.substring(5)); } } catch (IOException e) { } open = false; }); nap(150); return this;
        }
        String hears(String text) { server.get(Streams.class).publish("A", text); nap(200); return got.contains(text) ? "받음" : "안 옴"; }
    }
    static Web.Server server;
    static String token(int seconds) { return Mint.token(server.get(JwtEncoder.class), s -> s.until = seconds); }

    public static void main(String[] args) throws Exception {
        int[] w = {40, 18}; String[][] c = new String[5][2]; int i = 0;
        for (boolean on : new boolean[]{false, true}) {
            guard = on; MEMBERS.add("u1:A"); server = Web.start(App.class); var s = new Screen().connect(token(2));
            c[0][i] = s.hears("첫 소식"); nap(2000); c[1][i] = s.hears("기한 뒤 소식"); c[2][i] = s.open ? "열림" : "닫힘";
            var again = new Screen(); again.last = s.last; again.connect(token(60)); c[3][i] = again.got.contains("첫 소식") ? "처음부터 다시" : again.got.isEmpty() ? "빠진 것 없음" : String.join(", ", again.got);
            MEMBERS.remove("u1:A"); String h = again.hears("뺀 뒤 소식"); c[4][i] = h + (again.open ? "" : ", 닫힘"); i++;
            if (on) { var out = new Screen(); out.last = "0"; out.connect(token(60)); left = out.status; server.caller().get("/feed/A?access_token=" + token(60)); nap(200); try (var f = Files.list(App.logs)) { String all = f.map(p -> { try { return Files.readString(p); } catch (IOException e) { return ""; } }).reduce("", String::concat); logged = all.contains("access_token=eyJ"); header = all.contains("Bearer"); } }
            server.get(Streams.class).clock.shutdownNow(); server.close();
        }
        String[] n = {"구독한 뒤", "토큰의 기한이 지난 뒤", "그때 연결", "새 토큰으로 다시 연결해 받은 것", "소속에서 뺀 뒤"}; row(w, "A 지역 소식", "연결할 때만 확인", "보낼 때도 확인"); for (int k = 0; k < 5; k++) row(w, n[k], c[k][0], c[k][1]);
        say(""); row(w, "소속이 아닌 채 다시 연결", left); say(""); row(w, "서버의 접속 기록에", "토큰이"); row(w, "머리글로 보낸 요청", header ? "남음" : "안 남음"); row(w, "주소에 붙여 보낸 요청(?access_token=)", logged ? "남음" : "안 남음");
        System.exit(0);
    }
    static int left; static boolean logged, header;
}
