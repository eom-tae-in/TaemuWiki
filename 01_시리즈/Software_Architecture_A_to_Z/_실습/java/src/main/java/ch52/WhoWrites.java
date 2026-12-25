package ch52;

import static kit.Kit.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;

/** 포인트 표에 쓰는 사람을 코드에서 찾고, DB에서도 찾아요. */
public class WhoWrites {
    static Connection as(String name) { return open(System.getenv("PG_URL") + "&ApplicationName=" + name); }
    public static void main(String[] args) throws Exception {
        try (var admin = pg(); var api = as("return-api"); var night = as("night-batch"); var desk = as("psql")) {
            sql(admin, "DROP SCHEMA IF EXISTS s52 CASCADE"); try (var s = admin.createStatement()) { s.execute(Files.readString(Path.of("legacy/schema.sql"))); }
            //#region watch
            sql(admin, "CREATE TABLE s52.seen(app text, op text, depth int)", """
                    CREATE FUNCTION s52.watch() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                        INSERT INTO s52.seen VALUES (
                            current_setting('application_name'),
                            TG_OP, pg_trigger_depth());
                        RETURN NULL;
                    END $$""", """
                    CREATE TRIGGER watch AFTER INSERT OR UPDATE OR DELETE
                    ON s52.point FOR EACH ROW EXECUTE FUNCTION s52.watch()""");
            //#endregion
            // 하루 동안 일어난 일
            for (int i = 1; i <= 5; i++) { write(api, "INSERT INTO s52.rental VALUES(?, ?, 'B17', 30)", "R" + i, "U" + (i + 1) / 2); write(api, "UPDATE s52.rental SET returned = true WHERE id = ?", "R" + i); write(api, "INSERT INTO s52.point VALUES(?, 200, 'RETURN')", "U" + (i + 1) / 2); }
            sql(admin, "ALTER TABLE s52.point DISABLE TRIGGER watch", "INSERT INTO s52.point VALUES('U9', 700, 'OLD'), ('U8', 300, 'OLD')", "ALTER TABLE s52.point ENABLE TRIGGER watch");
            try (var s = night.createStatement()) { s.execute(Files.readString(Path.of("legacy/night.sql"))); }
            write(desk, "UPDATE s52.point SET amount = amount + 1000 WHERE rider = 'U2' AND why = 'WELCOME'");
            int[] w = {16, 20, 8, 30}; row(w, "접속 이름", "한 일", "줄 수", "코드 어디에 있나");
            for (var line : rows(admin, "SELECT app, op, depth, count(*) FROM s52.seen GROUP BY 1, 2, 3 ORDER BY 3, 1")) { var c = line.split(" \\| "); row(w, c[0], (c[2].equals("1") ? "" : "트리거가 ") + (c[1].equals("INSERT") ? "넣음" : "고침"), c[3], c[2].equals("1") ? c[0].equals("return-api") ? "반납 코드" : c[0].equals("night-batch") ? "밤 작업의 SQL 파일" : "어디에도 없음" : "DB의 트리거"); }
            say("\n반납 코드만 보면 %s가지, DB에서 보면 %s가지예요.", 1, one(admin, "SELECT count(*) FROM (SELECT DISTINCT app, depth FROM s52.seen) x")); sql(admin, "DROP SCHEMA s52 CASCADE");
        }
    }
}
