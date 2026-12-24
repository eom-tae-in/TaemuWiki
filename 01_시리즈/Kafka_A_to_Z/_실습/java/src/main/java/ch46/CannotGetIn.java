package ch46;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.Secure;
import org.apache.kafka.clients.admin.Admin;

/** 잠긴 문에 다섯 가지로 잘못 들어가 봐요. 어떤 실패는 까닭을 말해 주고, 어떤 실패는 시간만 흘러요. */
public class CannotGetIn {
    static void knock(String how, Properties p) {
        p.putIfAbsent("bootstrap.servers", BS); p.put("default.api.timeout.ms", "6000"); p.put("request.timeout.ms", "3000"); long t = System.nanoTime(); String told;
        try (var a = Admin.create(p)) { a.describeCluster().nodes().get(20, TimeUnit.SECONDS); told = "들어감"; }
        catch (Exception e) {
            Throwable c = e.getCause() == null ? e : e.getCause(); told = c.getClass().getSimpleName();
            for (var x = c; x != null; x = x.getCause()) if (x.getCause() == null && x.getMessage() != null) told += "\n    " + x.getMessage().lines().findFirst().get();
        }
        say("%s%.1f초  %s", wide(how, 34), (System.nanoTime() - t) / 1e9, told);
    }
    static Properties with(Properties p, String... more) { for (int i = 0; i < more.length; i += 2) p.put(more[i], more[i + 1]); return p; }

    public static void main(String[] args) throws Exception {
        String pw = Secure.password();
        try (var boss = Secure.boss()) { Secure.user(boss, "rewards", pw); }
        knock("모두 맞음", config(Secure.as("rewards", pw)));
        knock("암호화 없이(PLAINTEXT)", new Properties());
        knock("암호화만 하고 로그인 안 함(SSL)", with(config(Secure.as("rewards", pw)), "security.protocol", "SSL"));
        knock("다른 인증 기관을 믿음", with(config(Secure.as("rewards", pw)), "ssl.truststore.location", Secure.KEYS + "/other-ca.pem"));
        knock("증명서에 없는 이름으로 접속", with(config(Secure.as("rewards", pw)), "bootstrap.servers", BS.replace("127.0.0.1", "localhost")));
        knock("틀린 비밀번호", config(Secure.as("rewards", "틀림")));
    }
}
