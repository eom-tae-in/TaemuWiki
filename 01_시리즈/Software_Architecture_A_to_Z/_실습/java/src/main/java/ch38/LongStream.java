package ch38;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;

/** 이력이 길어지면 지금을 만드는 데 얼마나 걸릴까요? 스냅샷은 1,000건마다 하나예요. PostgreSQL. */
public class LongStream {
    static Connection db; static int read;
    static int fold(int from, int start) { read = 0; int balance = start; for (var r : rows(db, "SELECT change FROM event WHERE wallet = 'U1' AND version > ? ORDER BY version", from)) { balance += Integer.parseInt(r); read++; } return balance; }
    static double ms(Runnable work) { var all = new ArrayList<Double>(); for (int i = 0; i < 15; i++) { long t = System.nanoTime(); work.run(); all.add((System.nanoTime() - t) / 1e6); } Collections.sort(all); return all.get(7); }

    //#region snapshot
    static int withSnapshot() {
        var s = one(db, "SELECT version, balance FROM snapshot WHERE wallet = 'U1'"
                + " ORDER BY version DESC LIMIT 1").split(" \\| ");
        return fold(Integer.parseInt(s[0]), Integer.parseInt(s[1]));  // 그 뒤만
    }
    //#endregion

    public static void main(String[] args) {
        db = pg(); int[] w = {14, 26, 26, 10}; row(w, "이력", "처음부터 모두", "스냅샷과 그 뒤만", "잔액");
        for (int n : new int[]{100, 10_500, 200_500}) {
            sql(db, "DROP TABLE IF EXISTS event, snapshot", "CREATE TABLE event(wallet text, version int, change int, PRIMARY KEY(wallet, version))", "INSERT INTO event SELECT 'U1', i, 1 FROM generate_series(1, " + n + ") i",
                    "CREATE TABLE snapshot(wallet text, version int, balance int)", "INSERT INTO snapshot SELECT 'U1', i, i FROM generate_series(0, " + n + ", 1000) i", "ANALYZE event");
            double a = ms(() -> fold(0, 0)); int r1 = read, x = fold(0, 0); double b = ms(LongStream::withSnapshot); int r2 = read, y = withSnapshot();
            row(w, "%,d건".formatted(n), "%,d건 읽고 %.1fms".formatted(r1, a), "%,d건 읽고 %.1fms".formatted(r2, b), x == y ? "같음" : "다름");
        }
        sql(db, "DROP TABLE event, snapshot");
    }
}
