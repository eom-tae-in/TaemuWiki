package moduta;

import io.lettuce.core.ScriptOutputType;

/** 자전거 상태를 Redis에 "번호:상태"로 담아 두는 캐시. 31장의 두 방법이 들어 있어요. */
class BikeCache {
    final Db db; final RedisLock x; BikeCache(Db db, RedisLock x) { this.db = db; this.x = x; }
    String key = "bike:A:B17"; Runnable beforeSave = () -> { };

    // #region aside
    /** 흔한 방법: 없으면 원본에서 읽어 넣고, 바뀌면 지워요. */
    String readAside() {
        String hit = x.redis.get(key);
        if (hit != null) return hit;
        String fresh = fromDb();                         // 원본에서 읽고
        beforeSave.run();                                                // 기록
        x.redis.setex(key, 60, fresh);                   // 나중에 넣어요
        return fresh;
    }
    void evict() { x.redis.del(key); }
    // #endregion

    // #region newer
    static final String SAVE_IF_NEWER = """
            local old = redis.call('GET', KEYS[1])
            if old and tonumber(old:match('^%d+')) >= tonumber(ARGV[1])
            then return 0 end
            redis.call('SET', KEYS[1], ARGV[1] .. ':' .. ARGV[2], 'EX', ARGV[3])
            return 1
            """;

    /** 이미 있는 번호보다 클 때만 넣어요. 견주기와 넣기가 한 번에 끝나요. */
    boolean saveIfNewer(int version, String state, int seconds) {
        Long saved = x.redis.eval(SAVE_IF_NEWER, ScriptOutputType.INTEGER,
                new String[]{key}, "" + version, state, "" + seconds);
        return saved == 1;
    }
    // #endregion
    String readNewer() {
        String hit = x.redis.get(key); if (hit != null) return hit;
        String fresh = fromDb(); beforeSave.run(); saveIfNewer(version(fresh), state(fresh), 60);
        String now = x.redis.get(key); return now == null ? fresh : now;
    }
    String fromDb() { return db.jdbc.sql("SELECT version_no, bike_state FROM bike WHERE tenant_id = 'A' AND bike_id = 'B17'").query((r, i) -> r.getInt(1) + ":" + r.getString(2)).single(); }
    void hold() { if (db.jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = 'B17' AND bike_state = 'AVAILABLE'").update() != 1) throw new IllegalStateException("BIKE_UNAVAILABLE"); }
    static int version(String s) { return Integer.parseInt(s.split(":")[0]); }
    static String state(String s) { return s.split(":")[1]; }
}
