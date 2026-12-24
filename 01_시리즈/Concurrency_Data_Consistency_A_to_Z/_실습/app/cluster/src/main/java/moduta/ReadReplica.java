package moduta;

import static moduta.Db.*;

/** 원본에 쓰고 복제본에서 읽어요. 복제본은 2초 늦게 따라와요. PostgreSQL 17만 해요. */
class ReadReplica {
    public static void main(String[] args) throws Exception {
        var main = new Db("postgres"); var copy = new Db("postgres", 35434);
        main.run("schema.sql"); Thread.sleep(2500);
        System.out.println("[PostgreSQL 17, 복제본은 2초 늦음]");
        long start = System.nanoTime();
        main.jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();
        // #region position
        String mine = main.jdbc.sql("SELECT pg_current_wal_lsn()::text")
                .query(String.class).single();           // 내가 쓴 곳까지의 위치
        // #endregion
        say("원본에 승인한 직후: 원본 %s, 복제본 %s", main.bike("B17"), copy.bike("B17"));
        must(copy.bike("B17").equals("AVAILABLE·7"), "아직 옛 값이어야 해요");
        int asked = 0;
        // #region wait
        while (!copy.jdbc.sql("SELECT pg_last_wal_replay_lsn() >= ?::pg_lsn")
                .param(mine).query(Boolean.class).single()) {
            Thread.sleep(100);                           // 아직 못 따라왔어요
            asked++;                                     // 기록
        }
        // #endregion
        say("위치를 확인하며 기다린 뒤: 복제본 %s, %.1f초 걸림", copy.bike("B17"), (System.nanoTime() - start) / 1e9);
        must(copy.bike("B17").equals("HELD·8"), "이제 새 값");
        // 뒤로 가는 읽기: 원본과 복제본을 번갈아 읽으면
        main.jdbc.sql("UPDATE bike SET bike_state = 'AVAILABLE', version_no = 9 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();
        say("반납한 뒤 번갈아 읽기: 원본 %s, 복제본 %s, 원본 %s", main.bike("B17"), copy.bike("B17"), main.bike("B17"));
        must(asked > 5, "기다렸어야 해요");
    }
}
