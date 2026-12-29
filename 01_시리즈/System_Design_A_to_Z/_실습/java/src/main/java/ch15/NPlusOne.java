package ch15;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;

/** 대여소 50곳과 저마다의 빈 자전거 수. DB가 실제로 받은 문장 수를 DB에게 물어 세요. */
public class NPlusOne {
    // #region ways
    static long oneByOne(Connection c) throws Exception {
        long n = 0;
        for (var id : rows(c, "SELECT id FROM stations ORDER BY id LIMIT 50"))   // 1번
            n += count(c, Integer.parseInt(id));                                 // 50번
        return n;
    }
    static long count(Connection c, int station) throws Exception {
        return one(c, "SELECT count(*) FROM bikes WHERE station = ? AND free", station);
    }
    static long asOne(Connection c) throws Exception {
        return rows(c, """
            SELECT s.id, count(b.id) FROM
              (SELECT id FROM stations ORDER BY id LIMIT 50) s
              LEFT JOIN bikes b ON b.station = s.id AND b.free
             GROUP BY s.id""").stream()
            .mapToInt(r -> Integer.parseInt(r.split(" \\| ")[1])).sum();
    }
    // #endregion

    interface Way { long go(Connection c) throws Exception; }
    static void run(String title, Way way) throws Exception {
        try (var c = open()) {
            way.go(c); one(c, "SELECT pg_stat_statements_reset()::text");
            long t = System.nanoTime(); long sum = way.go(c); double ms = (System.nanoTime() - t) / 1e6;
            long calls = ((Number) one(c, "SELECT sum(calls) FROM pg_stat_statements WHERE query ~ 'stations|bikes' AND query !~ 'pg_stat'")).longValue();
            double db = ((Number) one(c, "SELECT sum(total_exec_time) FROM pg_stat_statements WHERE query ~ 'stations|bikes' AND query !~ 'pg_stat'")).doubleValue();
            say("%-10s  문장 %2d개  빈 자전거 %d대  DB가 일한 시간 %4.1fms  전체 %5.1fms", title, calls, sum, db, ms);
            for (double rtt : new double[]{0.5, 2}) say("              DB까지 왕복 %.1fms라면 기다림만 %5.1fms (계산)", rtt, calls * rtt);
        }
    }
    public static void main(String[] a) throws Exception {
        try (var c = open()) {
            script(c, """
                CREATE EXTENSION IF NOT EXISTS pg_stat_statements; DROP TABLE IF EXISTS stations, bikes;
                CREATE TABLE stations AS SELECT g AS id FROM generate_series(1, 300) g; ALTER TABLE stations ADD PRIMARY KEY (id);
                CREATE TABLE bikes AS SELECT g AS id, 1 + g % 300 AS station, g % 3 > 0 AS free FROM generate_series(1, 3000) g;
                CREATE INDEX ON bikes(station); ANALYZE""");
        }
        run("하나씩", NPlusOne::oneByOne); run("한 번에", NPlusOne::asOne);
    }
}
