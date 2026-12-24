package moduta;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** 두 번째 서버. 다른 프로세스라 메모리도, 자물쇠도 따로예요. 세울 자리에 오면 시험 프로그램에 물어보고 이어 가요. */
class SecondServer {
    public static void main(String[] args) {
        int test = Integer.parseInt(System.getProperty("moduta.gate"));
        Service.Hooks.beforeAttempt = c -> ask(test, "attempt " + String.join(" ", c.tenantId(), c.riderId(), c.key(), c.bikeId()));
        BeforeUpdate.then = () -> ask(test, "update");
        new SpringApplicationBuilder(ModutaApplication.class, Service.Hooks.class, BeforeUpdate.class).run(args);
    }
    static void ask(int port, String where) {
        try (var s = new Socket("127.0.0.1", port)) {
            s.getOutputStream().write((where + "\n").getBytes(StandardCharsets.UTF_8));
            new BufferedReader(new InputStreamReader(s.getInputStream())).readLine();                    // "이어 가"를 기다려요
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
