package ch16;

import lab.*;

import static lab.Lab.*;

/** 같은 대여소의 조회 수를 오백 번 올려요. 바로 쓰기와 모아서 쓰기의 원본 부담을 견줘요. */
public class Merge {
    static final int N = 500;
    public static void main(String[] args) throws Exception {
        try (var db = Db.mysql("rd16m", 4); var lab = Lab.redis()) {
            db.run("CREATE TABLE view_count (station VARCHAR(8) PRIMARY KEY, views INT NOT NULL);\nINSERT INTO view_count VALUES ('S1',0),('S2',0)");
            for (int i = 0; i < 200; i++) { db.update("UPDATE view_count SET views = views + 0 WHERE station='S1'"); lab.cmd().incr("lab05:warm"); }
            long t = System.nanoTime();
            for (int i = 0; i < N; i++) db.update("UPDATE view_count SET views = views + 1 WHERE station='S1'");
            say("바로 쓰기:   요청 %d번에 %,.0fms, 원본에 쓴 횟수 %d", N, (System.nanoTime() - t) / 1e6, N);
            t = System.nanoTime();
            // #region merge
            for (int i = 0; i < N; i++) lab.cmd().incr("lab05:{A:S2}:views");        // 요청은 여기까지만
            String sum = lab.cmd().getdel("lab05:{A:S2}:views");                      // 모아 둔 것을 꺼내면서 지우고
            db.update("UPDATE view_count SET views = views + ? WHERE station='S2'", sum);   // 한 번에 더해요
            // #endregion
            say("모아서 쓰기: 요청 %d번에 %,.0fms, 원본에 쓴 횟수 1", N, (System.nanoTime() - t) / 1e6);
            check("500", db.one("SELECT views FROM view_count WHERE station='S2'"), "합계는 같아요");
        }
    }
}
