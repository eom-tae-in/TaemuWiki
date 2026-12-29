package ch52;

import static lab.Lab.*;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.LongFunction;

/** 짧은 이름을 만드는 네 가지 방법. 백만 개를 만들어 몇 번 부딪히는지, 이웃의 이름을 맞힐 수 있는지 봐요. */
public class Codes {
    static final String LETTERS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    // #region make
    /** 번호를 62진법으로. 1 → 0000001, 62 → 0000010 */
    static String base62(long n, int length) {
        var out = new char[length];
        for (int i = length - 1; i >= 0; i--, n /= 62)
            out[i] = LETTERS.charAt((int) (n % 62));
        return new String(out);
    }
    /** 무작위. 부딪힐 수 있어요 */
    static String random(int length) {
        return base62(ThreadLocalRandom.current().nextLong(space(length)), length);
    }
    /** 주소를 갈아 만든 값. 같은 주소는 늘 같은 이름이에요 */
    static String hashed(String url, int length) throws Exception {
        var sha = MessageDigest.getInstance("SHA-256");
        var n = new BigInteger(1, sha.digest(url.getBytes(StandardCharsets.UTF_8)));
        return base62(n.mod(BigInteger.valueOf(space(length))).longValue(), length);
    }
    /** 번호를 큰 수로 곱해 흩어요. 62와 서로소라 절대 부딪히지 않아요 */
    static String mixed(long n, int length) {
        var m = BigInteger.valueOf(space(length));
        return base62(BigInteger.valueOf(n).multiply(MIX).mod(m).longValue(), length);
    }
    // #endregion
    static final BigInteger MIX = BigInteger.valueOf(2_654_435_761_987L);
    static long space(int length) { long n = 1; for (int i = 0; i < length; i++) n *= 62; return n; }

    static int hits(int count, LongFunction<String> make) {
        var seen = new HashSet<String>(count * 2); int hit = 0;
        for (long i = 1; i <= count; i++) if (!seen.add(make.apply(i))) hit++;
        return hit;
    }

    // #region look
    /** 빈 이름인지 보고 넣어요. 보고 나서 넣기 전에 남이 넣을 수 있어요 */
    static int lookThenPut(Connection c, String url) throws SQLException {
        for (int tries = 1; ; tries++) {
            var code = random(2);
            if (one(c, "SELECT code FROM loose WHERE code = ?", code) != null) continue;
            write(c, "INSERT INTO loose (code, url) VALUES (?, ?)", code, url);
            return tries;
        }
    }
    /** 넣어 보고, 안 들어가면 다시 뽑아요. 유일 조건이 정해요 */
    static int putOrRetry(Connection c, String url) throws SQLException {
        for (int tries = 1; ; tries++)
            if (write(c, """
                    INSERT INTO links (code, url) VALUES (?, ?)
                    ON CONFLICT (code) DO NOTHING""", random(2), url) == 1)
                return tries;
    }
    // #endregion

    interface Put { int go(Connection c, String url) throws SQLException; }

    /** 이름이 3,844개뿐인 두 자리에 사람 여덟이 3,000개를 넣어요. 부딪힘이 자주 나게 좁혔어요. */
    static long crowd(Put put) throws Exception {
        var tries = new AtomicLong();
        try (var pool = pool(8); var people = Executors.newFixedThreadPool(8)) {
            var work = new ArrayList<Future<?>>();
            for (int i = 0; i < 3_000; i++) {
                var url = "https://example.com/" + i;
                work.add(people.submit(() -> { try (var c = pool.getConnection()) { return tries.addAndGet(put.go(c, url)); } }));
            }
            for (var w : work) w.get();
        }
        return tries.get();
    }

    public static void main(String[] args) throws Exception {
        int million = 1_000_000;
        say("[이름 백만 개를 만들면]");
        say("  %s%s%s%s", pad("방법", 22), pad("5자리 겹침", 14), pad("7자리 겹침", 14), "1, 2, 3번째 이름(7자리)");
        LongFunction<String> url = i -> "https://example.com/page/" + i;
        record Way(String name, LongFunction<String> five, LongFunction<String> seven) {}
        for (var w : List.of(
                new Way("차례 번호", i -> base62(i, 5), i -> base62(i, 7)),
                new Way("무작위", i -> random(5), i -> random(7)),
                new Way("주소의 해시", i -> quiet(url.apply(i), 5), i -> quiet(url.apply(i), 7)),
                new Way("번호를 흩기", i -> mixed(i, 5), i -> mixed(i, 7))))
            say("  %s%s%s%s", pad(w.name, 22), pad("%,d".formatted(hits(million, w.five)), 14), pad("%,d".formatted(hits(million, w.seven)), 14),
                String.join(" ", w.seven.apply(1), w.seven.apply(2), w.seven.apply(3)));
        double n = million;
        say("  무작위의 계산값: n² ÷ (2 × 이름 수) = 5자리 %,.0f번, 7자리 %,.2f번", n * n / 2 / space(5), n * n / 2 / space(7));

        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS loose, links;
                CREATE TABLE loose (code text, url text);  CREATE INDEX ON loose (code);
                CREATE TABLE links (code text PRIMARY KEY, url text)""");
            say("\n[두 자리(3,844개)에 여덟 명이 3,000개를 함께 넣기]");
            long a = crowd(Codes::lookThenPut), b = crowd(Codes::putOrRetry);
            say("  보고 나서 넣기        뽑은 횟수 %,6d   한 이름에 주소가 둘 이상: %s개", a,
                one(c, "SELECT count(*) FROM (SELECT code FROM loose GROUP BY code HAVING count(*) > 1) t"));
            say("  넣어 보고 다시 뽑기   뽑은 횟수 %,6d   한 이름에 주소가 둘 이상: %s개", b,
                one(c, "SELECT count(*) FROM (SELECT code FROM links GROUP BY code HAVING count(*) > 1) t"));
            check(one(c, "SELECT count(*) FROM links").equals(3_000L), "넣은 수가 달라요");
            double expect = 0; for (int i = 0; i < 3_000; i++) expect += 3844.0 / (3844 - i);
            say("  계산한 뽑는 횟수: %,.0f번. 마지막에는 이름의 %.0f%%가 찼어요", expect, 3000 / 38.44);
        }
    }
    static String quiet(String url, int length) { try { return hashed(url, length); } catch (Exception e) { throw new IllegalStateException(e); } }
}
