package ch36;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;
import java.util.stream.Collectors;

/** 내 이용 내역 화면을 네 가지로 만들어요. 이용자 한 명의 대여는 1,000건, 전체는 10만 건이에요. PostgreSQL. */
public class FourScreens {
    static Connection db; static int calls, got;
    static List<String[]> ask(String sql, Object... args) { calls++; var r = rows(db, sql, args).stream().map(x -> x.split(" \\| ")).toList(); got += r.size(); return r; }
    static String in(Collection<String> ids) { return ids.stream().map(i -> "'" + i + "'").collect(Collectors.joining(",")); }

    //#region oneByOne
    /** 쓰기에 쓰던 조회를 그대로. 스무 건마다 두 번씩 더 물어요. */
    static List<String> oneByOne(String rider) {
        var out = new ArrayList<String>();
        for (var r : ask("SELECT id, station, closed_at FROM rental"
                + " WHERE rider = ? ORDER BY closed_at DESC LIMIT 20", rider)) {
            var name = ask("SELECT name FROM station WHERE id = ?", r[1]);
            var points = ask("SELECT points FROM ledger"
                    + " WHERE rental_id = ?", r[0]);
            out.add(r[0] + " " + name.getFirst()[0] + " " + points.getFirst()[0]);
        }
        return out;
    }
    //#endregion
    //#region compose
    /** 세 주인에게 묶어서 한 번씩 묻고 이어 붙여요. */
    static List<String> compose(String rider) {
        var mine = ask("SELECT id, station, closed_at FROM rental WHERE rider = ?"
                + " ORDER BY closed_at DESC LIMIT 20", rider);
        var names = map(ask("SELECT id, name FROM station WHERE id IN ("
                + in(mine.stream().map(r -> r[1]).toList()) + ")"));
        var points = map(ask("SELECT rental_id, points FROM ledger"
                + " WHERE rental_id IN ("
                + in(mine.stream().map(r -> r[0]).toList()) + ")"));
        return mine.stream().map(r ->
                r[0] + " " + names.get(r[1]) + " " + points.get(r[0])).toList();
    }
    //#endregion
    static Map<String, String> map(List<String[]> r) { return r.stream().collect(Collectors.toMap(x -> x[0], x -> x[1])); }
    static List<String> join(String rider, String order) { return ask("SELECT r.id, s.name, l.points FROM rental r JOIN station s ON s.id = r.station JOIN ledger l ON l.rental_id = r.id WHERE r.rider = ? ORDER BY " + order + " LIMIT 20", rider).stream().map(r -> String.join(" ", r)).toList(); }
    static List<String> projected(String rider, String order) { return ask("SELECT id, station_name, points FROM ride_history WHERE rider = ? ORDER BY " + order + " LIMIT 20", rider).stream().map(r -> String.join(" ", r)).toList(); }

    /** 점수가 높은 차례. 점수의 주인은 보상이고, 누구의 대여인지는 대여만 알아요. */
    static List<String> oneByOneByPoints(String rider) { var all = new ArrayList<String[]>(); for (var r : ask("SELECT id, station FROM rental WHERE rider = ?", rider)) all.add(new String[]{r[0], r[1], ask("SELECT points FROM ledger WHERE rental_id = ?", r[0]).getFirst()[0]}); return top(all).stream().map(r -> r[0] + " " + ask("SELECT name FROM station WHERE id = ?", r[1]).getFirst()[0] + " " + r[2]).toList(); }
    static List<String> composeByPoints(String rider) { var mine = ask("SELECT id, station FROM rental WHERE rider = ?", rider); var points = map(ask("SELECT rental_id, points FROM ledger WHERE rental_id IN (" + in(mine.stream().map(r -> r[0]).toList()) + ")")); var t = top(mine.stream().map(r -> new String[]{r[0], r[1], points.get(r[0])}).toList()); var names = map(ask("SELECT id, name FROM station WHERE id IN (" + in(t.stream().map(r -> r[1]).toList()) + ")")); return t.stream().map(r -> r[0] + " " + names.get(r[1]) + " " + r[2]).toList(); }
    static List<String[]> top(List<String[]> all) { return all.stream().sorted(Comparator.comparing((String[] r) -> -Integer.parseInt(r[2])).thenComparing(r -> r[0])).limit(20).toList(); }

    interface Screen { List<String> show(); }
    static void run(int[] w, String name, Screen recent, Screen best) { calls = got = 0; var a = recent.show(); String x = calls + "번, " + got + "줄"; calls = got = 0; var b = best.show(); row(w, name, x, "%,d번, %,d줄".formatted(calls, got), (a.equals(want1) && b.equals(want2)) ? "같음" : "다름"); }
    static List<String> want1, want2;

    public static void main(String[] args) {
        db = pg();
        sql(db, "DROP TABLE IF EXISTS rental, station, ledger, ride_history", "CREATE TABLE station(id text PRIMARY KEY, name text)", "INSERT INTO station SELECT 'S' || i, '대여소' || i FROM generate_series(1, 500) i",
                "CREATE TABLE rental(id text PRIMARY KEY, rider text, station text, closed_at timestamptz)", "INSERT INTO rental SELECT 'R' || lpad(i::text, 6, '0'), 'U' || (i % 100), 'S' || (1 + i % 487), timestamptz '2026-03-01' + i * interval '1 minute' FROM generate_series(1, 100000) i",
                "CREATE TABLE ledger(rental_id text PRIMARY KEY, points int)", "INSERT INTO ledger SELECT id, CASE WHEN right(id, 4)::int % 7 = 0 THEN 300 ELSE 200 END FROM rental", "CREATE INDEX ON rental(rider, closed_at)",
                "CREATE TABLE ride_history AS SELECT r.id, r.rider, r.closed_at, s.name AS station_name, l.points FROM rental r JOIN station s ON s.id = r.station JOIN ledger l ON l.rental_id = r.id", "CREATE INDEX ON ride_history(rider, closed_at)", "CREATE INDEX ON ride_history(rider, points)");
        String recent = "closed_at DESC", best = "points DESC, id"; want1 = join("U7", "r." + recent); want2 = join("U7", "l.points DESC, r.id");
        int[] w = {26, 20, 24}; row(w, "만드는 방법", "최근 20건", "점수 높은 20건", "보인 것");
        run(w, "하나씩 묻기", () -> oneByOne("U7"), () -> oneByOneByPoints("U7"));
        run(w, "묶어 묻고 이어 붙이기", () -> compose("U7"), () -> composeByPoints("U7"));
        run(w, "조인 하나", () -> join("U7", "r." + recent), () -> join("U7", "l.points DESC, r.id"));
        run(w, "조회용 표(투영)", () -> projected("U7", recent), () -> projected("U7", best));
        sql(db, "DROP TABLE rental, station, ledger, ride_history");
    }
}
