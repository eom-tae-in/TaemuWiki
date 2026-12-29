package ch48;

import static lab.Lab.*;

import java.sql.*;

/** 코드의 경계를 지켜도 표로는 새요. 통계 모듈이 대여의 표를 직접 읽을 때와, 대여가 내놓은 창(view)만 읽을 때를 견줘요. */
public class TableWall {
    static Connection as(String role) throws SQLException { var c = open(); script(c, "SET ROLE " + role); return c; }
    static void tell(String title, String role, String sql) throws SQLException {
        try (var c = as(role)) { say("  %s %s", pad(title, 34), String.join(", ", rows(c, sql))); }
        catch (SQLException e) { say("  %s 실패: %s", pad(title, 34), e.getMessage().lines().findFirst().orElse("").replace("ERROR: ", "")); }
    }
    static void fresh() throws SQLException { try (var c = open()) { script(c, """
        DROP SCHEMA IF EXISTS rental CASCADE; DROP SCHEMA IF EXISTS stats CASCADE;
        DROP ROLE IF EXISTS rental_app; DROP ROLE IF EXISTS stats_app; CREATE ROLE rental_app; CREATE ROLE stats_app;
        CREATE SCHEMA rental AUTHORIZATION rental_app; CREATE SCHEMA stats AUTHORIZATION stats_app;
        SET ROLE rental_app;
        CREATE TABLE rental.rides(id bigint PRIMARY KEY, region text, state text);
        INSERT INTO rental.rides SELECT g, CASE WHEN g % 3 = 0 THEN 'B' ELSE 'A' END, CASE WHEN g % 10 = 0 THEN 'ACTIVE' ELSE 'RETURNED' END FROM generate_series(1, 300) g"""); } }
    static void change(String sql) throws SQLException { try (var c = as("rental_app")) { script(c, sql); } }

    public static void main(String[] a) throws Exception {
        String direct = "SELECT region || ' ' || count(*) FROM rental.rides WHERE state = 'RETURNED' GROUP BY region ORDER BY 1";
        String window = "SELECT region || ' ' || count(*) FROM rental.finished_rides GROUP BY region ORDER BY 1";
        String split = "ALTER TABLE rental.rides RENAME state TO ride_state";
        fresh(); say("[통계가 대여의 표를 직접 읽음]");
        change("GRANT USAGE ON SCHEMA rental TO stats_app; GRANT SELECT ON rental.rides TO stats_app");
        tell("오늘의 통계", "stats_app", direct);
        change(split); tell("대여가 자기 칸 이름을 바꾼 뒤", "stats_app", direct);

        fresh(); say("[표마다 주인을 두고 창으로만 읽음]");
        // #region wall
        change("""
            CREATE VIEW rental.finished_rides AS           -- 밖에 약속한 모양
              SELECT id, region FROM rental.rides WHERE state = 'RETURNED';
            GRANT USAGE ON SCHEMA rental TO stats_app;
            GRANT SELECT ON rental.finished_rides TO stats_app""");
        // #endregion
        tell("통계가 표를 직접 읽으려 하면", "stats_app", direct);
        tell("창으로 읽으면", "stats_app", window);
        change(split); tell("대여가 자기 칸 이름을 바꾼 뒤", "stats_app", window);
        tell("통계가 대여를 고치려 하면", "stats_app", "UPDATE rental.rides SET region = 'A' WHERE id = 3 RETURNING id");
    }
}
