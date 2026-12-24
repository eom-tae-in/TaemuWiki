package ch23;

import lab.*;

import static lab.Lab.*;

/** 저장하는 자리가 번호를 견줘요. 늦게 온 41은 막히나요? */
public class Fence {
    // #region table
    static final String TABLE = """
            CREATE TABLE job_result (
                tenant_id VARCHAR(8) NOT NULL,
                job_id VARCHAR(24) NOT NULL,
                last_fence BIGINT NOT NULL,
                result_text VARCHAR(30) NOT NULL,
                PRIMARY KEY (tenant_id, job_id)
            );
            INSERT INTO job_result VALUES ('A','J1',40,'initial');
            """;
    // #endregion
    // #region save
    static int save(Db db, String text, long fence) {
        return db.update("""
                UPDATE job_result SET result_text = ?, last_fence = ?
                WHERE tenant_id = 'A' AND job_id = 'J1' AND last_fence < ?
                """, text, fence, fence);
    }
    // #endregion
    static String now(Db db) { return db.one("SELECT CONCAT(result_text, '·', last_fence) FROM job_result"); }

    public static void main(String[] args) {
        try (var db = Db.mysql("rd23", 4).run(TABLE)) {
            say("42가 먼저 도착:  42 저장 %d행, 41 저장 %d행 → %s", save(db, "new", 42), save(db, "old", 41), now(db));
            check("new·42", now(db), "새 결과가 남아요");
            db.run("UPDATE job_result SET result_text='initial', last_fence=40");
            int early = save(db, "old", 41); String between = now(db);
            say("42는 번호만 받고 아직 안 씀:  41 저장 %d행 → %s, 그다음 42 저장 %d행 → %s", early, between, save(db, "new", 42), now(db));
        }
    }
}
