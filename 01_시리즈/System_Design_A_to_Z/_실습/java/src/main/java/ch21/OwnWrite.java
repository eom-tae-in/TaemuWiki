package ch21;

import static lab.Lab.*;

import java.sql.*;
import java.util.*;
import java.util.concurrent.atomic.*;

/** 원본에 쓰고 곧바로 복제본에서 읽어요. 내가 방금 쓴 것이 보이나요? 인자는 원본, 가까운 복제본, 늦은 복제본의 주소예요. */
public class OwnWrite {
    static Connection main, near, late;

    static int seen(Connection c) throws SQLException { return one(c, "SELECT v FROM profile WHERE id = 1"); }

    // #region wait
    /** 내 변경이 적힌 자리(LSN)까지 복제본이 따라왔는지 물어봐요. 늦으면 원본에서 읽어요. */
    static int afterMyWrite(Connection replica, String lsn, long limitMs)
            throws Exception {
        long end = System.nanoTime() + limitMs * 1_000_000;
        do {
            boolean caughtUp = one(replica,
                "SELECT pg_last_wal_replay_lsn() >= ?::pg_lsn", lsn);
            if (caughtUp) return seen(replica);
            Thread.sleep(2);
        } while (System.nanoTime() < end);
        toMain++;
        return seen(main);
    }
    // #endregion
    static int toMain;
    interface Read { int go(String lsn) throws Exception; }
    static void run(String title, Read read) throws Exception {
        int old = 0; toMain = 0; var took = new ArrayList<Double>();
        for (int i = 1; i <= 50; i++) {
            write(main, "UPDATE profile SET v = v + 1 WHERE id = 1"); int mine = seen(main);
            String lsn = one(main, "SELECT pg_current_wal_lsn()::text");
            long t = System.nanoTime(); if (read.go(lsn) < mine) old++; took.add((System.nanoTime() - t) / 1e6);
        }
        say("%-25s 옛값 %2d/50   중앙값 %6.1fms   원본에서 %2d번", title, old, percentile(took, 50), toMain);
    }
    public static void main(String[] a) throws Exception {
        main = DriverManager.getConnection(a[0]); near = DriverManager.getConnection(a[1]); late = DriverManager.getConnection(a[2]);
        script(main, "DROP TABLE IF EXISTS profile; CREATE TABLE profile(id int PRIMARY KEY, v int); INSERT INTO profile VALUES (1, 0)"); Thread.sleep(800);
        say("[저장하고 곧바로 내 것 읽기]");
        run("가까운 복제본에서 바로", l -> seen(near));
        run("늦은 복제본에서 바로", l -> seen(late));
        run("내가 쓴 뒤에는 원본에서", l -> { toMain++; return seen(main); });
        run("가까운 쪽, 따라올 때까지", l -> afterMyWrite(near, l, 100));
        run("늦은 쪽, 100ms까지만", l -> afterMyWrite(late, l, 100));
        var on = new AtomicBoolean(true);
        var writer = Thread.ofPlatform().start(() -> { try (var c = DriverManager.getConnection(a[0])) { while (on.get()) { write(c, "UPDATE profile SET v = v + 1 WHERE id = 1"); Thread.sleep(20); } } catch (Exception e) { throw new IllegalStateException(e); } });
        Thread.sleep(600); say("%n[남이 계속 고치는 값을 100번 읽기]"); back("두 복제본을 번갈아", i -> i % 2 == 0 ? near : late); back("늘 같은 복제본", i -> late); on.set(false); writer.join();
    }
    static void back(String title, java.util.function.IntFunction<Connection> pick) throws Exception {
        int last = 0, back = 0; for (int i = 0; i < 100; i++) { int v = seen(pick.apply(i)); if (v < last) back++; last = v; Thread.sleep(10); }
        say("%-22s 앞서 본 것보다 옛값이 나온 횟수 %d번", title, back);
    }
}
