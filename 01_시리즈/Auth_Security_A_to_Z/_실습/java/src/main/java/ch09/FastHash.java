package ch09;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kit.Kit.*;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/** 비밀번호를 SHA-256으로 저장한 표가 새어 나갔어요. 맞혀 보는 데 얼마나 걸리나요? */
public class FastHash {
    // #region wrong
    static String kept(String password) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(sha.digest(password.getBytes(UTF_8)));
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var words = List.of("123456", "password", "qwerty1234", "iloveyou", "bicycle2026", "letmein", "seoul1234", "dragon");
        var people = new LinkedHashMap<String, String>(); people.put("u1", "seoul1234"); people.put("u2", "bicycle2026"); people.put("u3", "seoul1234"); people.put("m1", "길고 아무 데도 없는 문장 하나");
        // 새어 나간 표에서
        var leaked = new LinkedHashMap<String, String>(); for (var e : people.entrySet()) leaked.put(e.getKey(), kept(e.getValue()));
        say("같은 값이 적힌 회원: %s", leaked.get("u1").equals(leaked.get("u3")) ? "u1과 u3 (비밀번호가 같다는 것이 드러나요)" : "없음");
        int tried = 0; var found = new java.util.TreeSet<String>();
        for (String word : words) { tried++; String h = kept(word); for (var e : leaked.entrySet()) if (e.getValue().equals(h)) found.add(e.getKey()); }
        say("흔한 말 %d개를 한 번씩 계산해서 맞힌 회원: %s", tried, String.join(", ", found));
        say("");
        // 한 번 계산하는 데 드는 시간
        var bcrypt = new BCryptPasswordEncoder(10); String b1 = bcrypt.encode("seoul1234"), b2 = bcrypt.encode("seoul1234");
        for (int i = 0; i < 200_000; i++) kept("warm" + i);
        long t0 = System.nanoTime(); int n = 0; while (System.nanoTime() - t0 < 1_000_000_000L) { kept("guess" + n); n++; }
        long t1 = System.nanoTime(); int m = 0; while (System.nanoTime() - t1 < 2_000_000_000L) { bcrypt.matches("guess" + m, b1); m++; }
        int[] width = {24, 26, 30};
        row(width, "저장 방법", "1초에 맞혀 본 횟수", "같은 비밀번호의 저장값");
        row(width, "SHA-256", String.format("약 %,d만", Math.round(n / 1e4)), "같음");
        row(width, "bcrypt(강도 10)", String.format("약 %,d", Math.round(m / 2.0 / 1) ), b1.equals(b2) ? "같음" : "다름");
        say("이 컴퓨터의 자바 스레드 하나로 잰 값이에요. 공격자는 훨씬 빠른 장비를 써요.");
    }
}
