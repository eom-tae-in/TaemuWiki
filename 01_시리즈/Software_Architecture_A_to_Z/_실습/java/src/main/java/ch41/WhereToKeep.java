package ch41;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;

/** 지역 다섯의 대여를 두는 세 가지 방법. 지역마다 1,000건이에요. PostgreSQL. */
public class WhereToKeep {
    static final List<String> REGIONS = List.of("a", "b", "c", "d", "e"); static int statements;
    static Connection city(String r) { return open(System.getenv("PG_URL").replace("/postgres?", "/city_" + r + "?")); }
    static void fill(Connection db, String table, String region) { sql(db, "INSERT INTO " + table + " SELECT '" + region + "', 'R' || i, 'U' || (i % 50) FROM generate_series(1, 1000) i"); }
    static void ddl(Connection db, String s) { sql(db, s); statements++; }
    static final String COLUMNS = "(tenant text, id text, rider text, PRIMARY KEY(tenant, id))";

    public static void main(String[] args) throws Exception {
        int[] w = {22, 18, 16, 16, 12}; row(w, "두는 방법", "조건을 빼먹으면", "칸 하나 더하기", "다섯 지역 통계", "필요한 연결");
        try (var db = pg()) {
            sql(db, "DROP TABLE IF EXISTS rental", "CREATE TABLE rental" + COLUMNS); for (String r : REGIONS) fill(db, "rental", r);
            //#region forgot
            String forgot = "SELECT count(DISTINCT tenant) FROM rental"; // 지역 조건이 없음
            //#endregion
            String leak = one(db, forgot) + "곳이 보임"; statements = 0; ddl(db, "ALTER TABLE rental ADD COLUMN station text"); one(db, "SELECT count(*) FROM rental");
            row(w, "한 표에 지역 칸", leak, statements + "번", "1번 물음", "1개"); sql(db, "DROP TABLE rental");

            for (String r : REGIONS) { sql(db, "DROP SCHEMA IF EXISTS city_" + r + " CASCADE", "CREATE SCHEMA city_" + r, "CREATE TABLE city_" + r + ".rental" + COLUMNS); fill(db, "city_" + r + ".rental", r); }
            sql(db, "SET search_path = city_a"); leak = one(db, forgot) + "곳만 보임"; statements = 0; for (String r : REGIONS) ddl(db, "ALTER TABLE city_" + r + ".rental ADD COLUMN station text");
            int asked = 0, total = 0; for (String r : REGIONS) { total += Integer.parseInt(one(db, "SELECT count(*) FROM city_" + r + ".rental")); asked++; }
            row(w, "지역마다 스키마", leak, statements + "번", asked + "번 물음", "1개"); for (String r : REGIONS) sql(db, "DROP SCHEMA city_" + r + " CASCADE");

            for (String r : REGIONS) { sql(db, "DROP DATABASE IF EXISTS city_" + r, "CREATE DATABASE city_" + r); try (var c = city(r)) { sql(c, "CREATE TABLE rental" + COLUMNS); fill(c, "rental", r); } }
            statements = asked = total = 0; try (var c = city("a")) { leak = one(c, forgot) + "곳만 보임"; } for (String r : REGIONS) try (var c = city(r)) { ddl(c, "ALTER TABLE rental ADD COLUMN station text"); total += Integer.parseInt(one(c, "SELECT count(*) FROM rental")); asked++; }
            row(w, "지역마다 DB", leak, statements + "번", asked + "번 물음", asked + "개"); for (String r : REGIONS) sql(db, "DROP DATABASE city_" + r);
        }
    }
}
