package ch24;

import static kit.Kit.*;

import java.sql.Connection;
import java.util.*;

/** 한 PostgreSQL 안에서 스키마와 계정으로 주인을 정하고, 계정마다 무엇이 되는지 하나씩 해 봐요. */
public class WhoMayWrite {
    static final String[] SETUP = {
        "DROP SCHEMA IF EXISTS own_rental CASCADE", "DROP SCHEMA IF EXISTS own_rewards CASCADE", "CREATE SCHEMA own_rental", "CREATE SCHEMA own_rewards",
        "CREATE TABLE own_rental.rental(id text PRIMARY KEY, rider text, closed_at timestamptz)", "CREATE TABLE own_rewards.ledger(rental_id text, points int)",
        "INSERT INTO own_rental.rental VALUES('R1', 'U1', '2026-03-31T14:59:59.999Z')", "CREATE VIEW own_rental.closed_rentals AS SELECT id, closed_at FROM own_rental.rental WHERE closed_at IS NOT NULL"};
    //#region grants
    static final String[] GRANTS = {
        "GRANT USAGE ON SCHEMA own_rental TO rental_app, stats_app",
        "GRANT SELECT, INSERT, UPDATE ON own_rental.rental TO rental_app",
        "GRANT SELECT ON own_rental.closed_rentals TO rental_app, stats_app",
        "GRANT USAGE ON SCHEMA own_rewards TO rewards_app",
        // 원장에는 고치기(UPDATE)를 주지 않아요
        "GRANT SELECT, INSERT ON own_rewards.ledger TO rewards_app"
    };
    //#endregion

    public static void main(String[] args) throws Exception {
        var roles = List.of("rental_app", "rewards_app", "stats_app");
        try (var db = pg()) {
            for (var r : roles) sql(db, "DO $$ BEGIN CREATE ROLE " + r + " LOGIN; EXCEPTION WHEN duplicate_object THEN NULL; END $$");
            sql(db, SETUP); sql(db, GRANTS);
        }
        var jobs = new LinkedHashMap<String, String>();
        jobs.put("대여 표 읽기", "SELECT count(*) FROM own_rental.rental");
        jobs.put("대여 표 고치기", "UPDATE own_rental.rental SET rider = rider WHERE id = 'R1'");
        jobs.put("공개한 조회 읽기", "SELECT count(*) FROM own_rental.closed_rentals");
        jobs.put("원장에 더하기", "INSERT INTO own_rewards.ledger VALUES('R1', 200)");
        jobs.put("원장 고치기", "UPDATE own_rewards.ledger SET points = 300 WHERE rental_id = 'R1'");
        int[] w = {22, 16, 16}; row(w, "시킨 일", "대여 계정", "보상 계정", "통계 계정");
        for (var j : jobs.entrySet()) {
            var cells = new ArrayList<Object>(List.of(j.getKey()));
            for (var r : roles) try (var c = open(System.getenv("PG_URL").replace("user=postgres", "user=" + r))) { cells.add(tryIt(c, j.getValue())); }
            row(w, cells.toArray());
        }
    }
    static String tryIt(Connection c, String sql) { try { sql(c, sql); return "됨"; } catch (Sql e) { return "거절 " + e.state; } }
}
