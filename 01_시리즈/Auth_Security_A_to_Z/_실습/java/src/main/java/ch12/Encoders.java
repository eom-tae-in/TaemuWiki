package ch12;

import static kit.Kit.*;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 비밀번호 저장값에는 무엇이 들어 있고, 한 번 확인하는 데 얼마나 걸리나요? 비밀번호는 켤 때마다 새로 만들어요. */
public class Encoders {
    static final String SECRET = UUID.randomUUID().toString();

    public static void main(String[] args) {
        // #region basic
        PasswordEncoder encoder =
                PasswordEncoderFactories.createDelegatingPasswordEncoder();
        String first = encoder.encode(SECRET);        // 저장할 값
        String again = encoder.encode(SECRET);        // 같은 비밀번호로 한 번 더
        boolean same = first.equals(again);
        boolean right = encoder.matches(SECRET, first);
        boolean wrong = encoder.matches(SECRET + "!", first);
        // #endregion
        say("저장값의 모양: %s", first.replaceAll("(\\$2a\\$10\\$).*", "$1(솔트 22글자)(결과 31글자)"));
        say("두 번 저장한 값이 같나: %s / 맞는 비밀번호: %s / 틀린 비밀번호: %s", same, right, wrong);
        say("");
        int[] w = {30, 16, 20};
        row(w, "방법과 강도", "한 번 확인", "1초에(코어 하나)");
        time(w, "bcrypt 강도 8", new BCryptPasswordEncoder(8)); time(w, "bcrypt 강도 10(처음 값)", new BCryptPasswordEncoder(10)); time(w, "bcrypt 강도 12", new BCryptPasswordEncoder(12));
        time(w, "Argon2id 16MB, 2번", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8());
        say("");
        String ko = "가".repeat(24), longer = ko + "나";
        say("한글 24글자는 %d바이트: %s", ko.getBytes(StandardCharsets.UTF_8).length, attempt(() -> encoder.encode(ko).isEmpty() ? "" : "저장됨"));
        say("한글 25글자는 %d바이트: %s", longer.getBytes(StandardCharsets.UTF_8).length, attempt(() -> encoder.encode(longer)).replace("IllegalArgumentException: ", ""));
        String cut = encoder.encode(first72(longer));                       // 오류를 피하려고 앞 72바이트만 저장한 판
        say("앞 72바이트만 잘라 저장하면, 끝 글자가 다른 비밀번호로 로그인: %s", encoder.matches(first72(ko + "다"), cut) ? "됨" : "안 됨");
    }
    static String first72(String s) { return new String(s.getBytes(StandardCharsets.UTF_8), 0, 72, StandardCharsets.UTF_8); }
    static void time(int[] w, String name, PasswordEncoder e) {
        String kept = e.encode(SECRET); for (int i = 0; i < 3; i++) e.matches(SECRET, kept);
        int n = 0; long t = System.nanoTime(); while (System.nanoTime() - t < 1_200_000_000L) { e.matches(SECRET, kept); n++; }
        double ms = (System.nanoTime() - t) / 1e6 / n; row(w, name, ms < 10 ? String.format("%.0fms", ms) : Math.round(ms) + "ms", "약 " + Math.round(1000 / ms));
    }
}
