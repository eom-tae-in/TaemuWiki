import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.security.crypto.scrypt.SCryptPasswordEncoder;

/** 24-05 ⑥~⑧ 진짜 bcrypt·scrypt·Argon2id(스프링 시큐리티 + 바운시캐슬), 연습용 비밀번호로만: mvn -q compile exec:exec */
public class PasswordEncoders {
    static final Map<String, PasswordEncoder> ALL = new LinkedHashMap<>();
    static {
        ALL.put("PBKDF2-SHA256 60만 번   ", new Pbkdf2PasswordEncoder("", 16, 600_000, Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256));
        ALL.put("bcrypt 비용 10          ", new BCryptPasswordEncoder(10));
        ALL.put("bcrypt 비용 12          ", new BCryptPasswordEncoder(12));
        ALL.put("scrypt N=2^17, r=8, p=1 ", new SCryptPasswordEncoder(1 << 17, 8, 1, 32, 16));
        ALL.put("Argon2id 19MiB, 2번, p=1", new Argon2PasswordEncoder(16, 32, 1, 19 * 1024, 2));
    }

    public static void main(String[] args) throws Exception {
        String pw = "연습용-비밀번호-1";
        System.out.println("⑥ 다섯 방식으로 저장하고 확인하기 — 확인 한 번의 시간, 쓰는 메모리, 이 컴퓨터(CPU " + Runtime.getRuntime().availableProcessors() + "개)가 1초에 처리하는 로그인");
        for (var e : ALL.entrySet()) {
            PasswordEncoder enc = e.getValue();
            String stored = enc.encode(pw);
            for (int i = 0; i < 5; i++) enc.matches(pw, stored);                                 // 예열
            long best = Long.MAX_VALUE;
            for (int i = 0; i < 5; i++) { long t = System.nanoTime(); if (!enc.matches(pw, stored)) throw new AssertionError(); best = Math.min(best, System.nanoTime() - t); }
            long alloc = allocated(() -> enc.matches(pw, stored));
            System.out.printf("  %s 확인 %4d ms | 할당 %7.1f MB | 로그인 %5.1f번/초%n", e.getKey(), best / 1_000_000, alloc / 1048576.0, throughput(enc, pw, stored));
            System.out.println("      " + stored.substring(0, Math.min(72, stored.length())) + (stored.length() > 72 ? "…" : "") + " (" + stored.length() + "자)");
        }

        System.out.println("\n⑦ bcrypt의 72바이트 — 한글은 한 글자에 3바이트라 24자까지");
        BCryptPasswordEncoder b = new BCryptPasswordEncoder(4);                                    // 규칙만 보려고 비용을 낮춤
        String p24 = "가".repeat(24);
        System.out.println("  24자(72바이트) encode → 성공");
        String stored24 = b.encode(p24);
        try { b.encode(p24 + "나"); System.out.println("  25자 encode → 성공"); } catch (IllegalArgumentException e) { System.out.println("  25자(75바이트) encode → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        System.out.println("  24자로 저장한 값에, 뒤에 글자를 더 붙여 로그인 → " + b.matches(p24 + "아무거나 더", stored24) + "  ← 73번째 바이트부터는 안 봐요");
        PasswordEncoder argon = ALL.get("Argon2id 19MiB, 2번, p=1");
        System.out.println("  Argon2id로 같은 일 → " + argon.matches(p24 + "아무거나 더", argon.encode(p24)));

        System.out.println("\n⑧ 저장 방식 바꾸기 — 스프링 시큐리티의 DelegatingPasswordEncoder");
        PasswordEncoder spring = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        String now = spring.encode(pw);
        System.out.println("  기본 저장 값 → " + now.substring(0, 20) + "… | 확인 " + spring.matches(pw, now) + ", 다시 저장할까? " + spring.upgradeEncoding(now));
        var moved = new DelegatingPasswordEncoder("argon2id", Map.of("argon2id", argon, "bcrypt", new BCryptPasswordEncoder(), "pbkdf2", ALL.get("PBKDF2-SHA256 60만 번   ")));
        System.out.println("  기본을 Argon2id로 바꾼 뒤, 옛 bcrypt 값 → 확인 " + moved.matches(pw, now) + ", 다시 저장할까? " + moved.upgradeEncoding(now));
        if (moved.matches(pw, now) && moved.upgradeEncoding(now)) now = moved.encode(pw);           // 로그인 성공 순간에만 원래 비밀번호를 알 수 있어요
        System.out.println("  로그인 성공 때 다시 저장 → " + now.substring(0, 42) + "… | 다시 저장할까? " + moved.upgradeEncoding(now));
        String[] d = Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(pw).split("\\$");
        System.out.println("  스프링의 Argon2 기본 설정 → " + d[1] + " " + d[3] + "  (OWASP 권고는 m=19456,t=2,p=1)");
        try { moved.matches(pw, "$2a$10$아이디가없는옛값"); } catch (IllegalArgumentException e) { System.out.println("  {id}가 없는 옛 값 → " + e.getClass().getSimpleName() + ": " + e.getMessage().split("\\. ")[0]); }
    }

    static long allocated(Callable<?> c) throws Exception {
        var mx = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long b = mx.getCurrentThreadAllocatedBytes(); c.call(); return mx.getCurrentThreadAllocatedBytes() - b;
    }

    static double throughput(PasswordEncoder enc, String pw, String stored) throws Exception {
        int n = Runtime.getRuntime().availableProcessors();
        long end = System.nanoTime() + 2_000_000_000L, t0 = System.nanoTime();
        try (var ex = Executors.newFixedThreadPool(n)) {
            List<Future<Integer>> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(ex.submit(() -> { int c = 0; while (System.nanoTime() < end) { enc.matches(pw, stored); c++; } return c; }));
            int sum = 0; for (var f : l) sum += f.get();
            return sum / ((System.nanoTime() - t0) / 1e9);
        }
    }
}
