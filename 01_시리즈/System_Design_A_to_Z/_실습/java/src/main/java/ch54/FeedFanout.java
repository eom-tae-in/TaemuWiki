package ch54;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;

/** 뉴스 피드. 올릴 때 나눠 주기, 볼 때 모으기, 섞기. 그리고 방금 차단한 사람에게도 보이는지 봐요. */
public class FeedFanout {
    static final int FANS = 200_000, READERS = 20_000, FOLLOWS = 50, STAR = 0;

    // #region push
    /** 올릴 때: 구독하는 사람마다 목록에 한 줄 */
    static int push(Connection c, long post, int author) throws SQLException {
        return write(c, """
            INSERT INTO feeds (owner, post, author)
            SELECT follower, ?, author FROM follows WHERE author = ?""", post, author);
    }
    // #endregion

    // #region pull
    /** 볼 때: 구독하는 작가마다 새 글 20개를 찾아 합쳐요 */
    static final String PULL = """
        SELECT p.id FROM follows f CROSS JOIN LATERAL (
            SELECT id FROM posts WHERE author = f.author ORDER BY id DESC LIMIT 20) p
         WHERE f.follower = ? ORDER BY p.id DESC LIMIT 20""";
    // #endregion
    static final String FEED = "SELECT post FROM feeds WHERE owner = ? ORDER BY post DESC LIMIT 20";

    // #region mix
    /** 섞기: 보통 글은 목록에서, 유명한 작가의 글은 볼 때. 지금 볼 수 있는지도 확인해요 */
    static final String MIX = """
        SELECT x.post FROM (
            (SELECT post, author FROM feeds
              WHERE owner = ?1 ORDER BY post DESC LIMIT 40)
            UNION ALL
            (SELECT p.id, p.author
               FROM stars s JOIN follows f ON f.author = s.author AND f.follower = ?1
              CROSS JOIN LATERAL (SELECT id, author FROM posts WHERE author = s.author
                                   ORDER BY id DESC LIMIT 40) p
              ORDER BY p.id DESC LIMIT 40)) x
         WHERE NOT EXISTS (SELECT 1 FROM blocks b
                            WHERE b.author = x.author AND b.reader = ?1)
         ORDER BY x.post DESC LIMIT 20""";
    // #endregion

    static long post(Connection c, int author) throws SQLException { return one(c, "INSERT INTO posts (author) VALUES (?) RETURNING id", author); }
    static List<String> mix(Connection c, int reader) throws SQLException { return rows(c, MIX.replace("?1", String.valueOf(reader))); }
    interface Step { void go(int i) throws Exception; }
    static double took(int times, Step s) throws Exception {
        var all = new ArrayList<Double>(); for (int i = 0; i < times; i++) { long t = System.nanoTime(); s.go(i); if (i >= times / 5) all.add((System.nanoTime() - t) / 1e6); }
        return percentile(all, 50);
    }

    public static void main(String[] args) throws Exception {
        try (var c = open()) {
            script(c, """
                DROP TABLE IF EXISTS follows, posts, feeds, stars, blocks;
                CREATE TABLE follows (follower int, author int, PRIMARY KEY (follower, author)); CREATE TABLE posts (id bigserial PRIMARY KEY, author int);
                CREATE TABLE feeds (owner int, post bigint, author int, PRIMARY KEY (owner, post)); CREATE TABLE stars (author int PRIMARY KEY); CREATE TABLE blocks (author int, reader int, PRIMARY KEY (author, reader));
                INSERT INTO stars VALUES (0);
                INSERT INTO follows SELECT u, 0 FROM generate_series(1, 200000) u;
                INSERT INTO follows SELECT u, 1 + (u * 31 + k * 41) % 2000 FROM generate_series(1, 20000) u, generate_series(1, 50) k ON CONFLICT DO NOTHING;
                INSERT INTO follows SELECT 20001, a FROM generate_series(1, 2000) a;
                CREATE INDEX ON follows (author); INSERT INTO posts (author) SELECT (g * 7) % 2001 FROM generate_series(1, 60000) g; CREATE INDEX ON posts (author, id DESC);
                INSERT INTO feeds SELECT f.follower, p.id, p.author FROM follows f JOIN posts p ON p.author = f.author WHERE (f.follower <= 2000 OR f.follower = 20001) AND f.author > 0 AND p.id > 50000""");
            for (var t : List.of("follows", "posts", "feeds")) script(c, "VACUUM ANALYZE " + t);
            int[] lines = new int[2];
            double normal = took(20, i -> lines[0] = push(c, post(c, 1 + i), 1 + i)), star = took(3, i -> lines[1] = push(c, post(c, STAR), STAR));
            double write = took(20, i -> post(c, 1 + i));
            Step[] ways = {i -> rows(c, PULL, 1 + i * 17 % 2000), i -> rows(c, PULL, 20_001), i -> rows(c, FEED, 1 + i * 17 % 2000), i -> rows(c, FEED, 20_001), i -> mix(c, 1 + i * 17 % 2000), i -> mix(c, 20_001)};
            var see = new ArrayList<Double>(); for (var w : ways) see.add(took(100, w));
            say("[글 하나를 올리고, 피드 20개를 보는 시간. 보통 작가의 구독자 %,d명, 유명한 작가 %,d명]", lines[0], lines[1]);
            say("  %s%s%s%s", pad("방법", 24), pad("보통 작가의 글", 18), pad("유명한 작가의 글", 20), pad("구독 50곳", 12) + "구독 2,000곳");
            say("  %s%s%s%s%.1fms", pad("볼 때 모으기", 24), pad("%.1fms".formatted(write), 18), pad("%.1fms".formatted(write), 20), pad("%.1fms".formatted(see.get(0)), 12), see.get(1));
            say("  %s%s%s%s%.1fms", pad("올릴 때 나눠 주기", 24), pad("%.1fms".formatted(normal), 18), pad("%,.0fms".formatted(star), 20), pad("%.1fms".formatted(see.get(2)), 12), see.get(3));
            say("  %s%s%s%s%.1fms", pad("섞기 + 볼 때 확인", 24), pad("%.1fms".formatted(normal), 18), pad("%.1fms".formatted(write), 20), pad("%.1fms".formatted(see.get(4)), 12), see.get(5));

            int author = one(c, "SELECT author FROM follows WHERE follower = 7 AND author > 0 ORDER BY author LIMIT 1"); long hot = post(c, author); push(c, hot, author);
            write(c, "INSERT INTO blocks VALUES (?, 7)", author);
            say("\n[글을 나눠 준 뒤 7번 손님을 차단]");
            say("  미리 만든 목록 그대로: %s", rows(c, FEED, 7).contains(String.valueOf(hot)) ? "차단한 글이 보임" : "안 보임");
            say("  볼 때 권한을 확인:     %s, 그래도 %d개를 채움", mix(c, 7).contains(String.valueOf(hot)) ? "차단한 글이 보임" : "안 보임", mix(c, 7).size());
            check(!mix(c, 7).contains(String.valueOf(hot)), "차단한 글이 보여요");
        }
    }
}
