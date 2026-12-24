package moduta;

import static moduta.Db.*;

import java.util.*;

/** T18: 순서가 뒤집힌 이벤트. 최신만 남겨도 되는 것과 안 되는 것을 견줘요. */
class Versions {
    public static void main(String[] args) throws Exception {
        must(OrderedKt.onSnapshot(7, 10) == Move.APPLY && OrderedKt.onSnapshot(10, 8) == Move.IGNORE, "판정");
        Db.each(db -> {
            db.run("order.sql"); var said = new ArrayList<String>();
            for (var e : new Object[][]{{10, "HELD"}, {8, "HELD"}, {10, "HELD"}}) said.add(e[0] + "번 " + show(db, (int) e[0], (String) e[1]));
            say("자전거 상태(전체), 10 → 8 → 10: %s. 화면 %s", String.join(", ", said), db.jdbc.sql("SELECT bike_state, version_no FROM bike_view").query((r, i) -> r.getString(1) + "·" + r.getInt(2)).single());
            say("같은 10번인데 내용이 다르면: %s", show(db, 10, "AVAILABLE"));
            for (int[] e : new int[][]{{9, -50}, {8, 200}, {9, -50}}) latestOnly(db, e[0], e[1]);
            var w = new Wallets(db); say("지갑(변화량), 최신 번호만 남기기: %s", w.now()); must(w.now().endsWith("950점"), "200점이 사라져야 해요");
            db.run("order.sql"); var moves = new ArrayList<Move>(); for (int[] e : new int[][]{{9, -50}, {8, 200}, {9, -50}}) { moves.add(w.change(e[0], e[1])); if (moves.size() == 1) say("지갑, 9번이 먼저 오면: %s, %s, 기다리는 것 %d개", moves.get(0), w.now(), w.waiting()); }
            say("지갑, 9 → 8 → 9를 모두 받으면: %s, %s, 기다리는 것 %d개", moves, w.now(), w.waiting()); must(w.now().equals("버전 9, 1,150점"), "둘 다 한 번씩");
            say("같은 9번인데 −70점이면: %s", w.change(9, -70));
            // 받았다고 먼저 적고, 기다리는 값은 메모리에만 둔 구현
            db.run("order.sql"); db.run("event.sql"); var memory = new HashMap<Integer, Integer>(); for (int[] e : new int[][]{{9, -50}}) { early(db, e[0], e[1], memory); }
            memory.clear();                                                                             // 서버가 다시 켜짐
            for (int[] e : new int[][]{{8, 200}, {9, -50}}) early(db, e[0], e[1], memory);
            say("받았다고 먼저 적고 메모리에 뒀다가 다시 켜지면: %s", w.now()); must(w.now().equals("버전 8, 1,200점"), "−50이 사라져야 해요");
        });
    }
    // #region show
    /** 모든 필드가 든 사본이라 더 새 것만 덮어쓰면 돼요. */
    static Move show(Db db, int version, String state) {
        int rows = db.jdbc.sql("""
                UPDATE bike_view SET bike_state = ?, version_no = ?
                WHERE tenant_id = 'A' AND bike_id = 'B17' AND version_no < ?
                """).params(state, version, version).update();
        if (rows == 1) return Move.APPLY;
        return sameVersionOtherState(db, version, state)
                ? Move.CONFLICT : Move.IGNORE;           // 같은 번호, 다른 내용?
    }
    // #endregion
    static boolean sameVersionOtherState(Db db, int version, String state) { return db.jdbc.sql("SELECT COUNT(*) FROM bike_view WHERE bike_id = 'B17' AND version_no = ? AND bike_state <> ?").params(version, state).query(Integer.class).single() == 1; }
    // #region latest
    /** 틀린 예: 변화량에도 "더 새 것만"을 써요. */
    static int latestOnly(Db db, int version, int points) {
        return db.jdbc.sql("""
                UPDATE wallet SET balance = balance + ?, version_no = ?
                WHERE tenant_id = 'A' AND rider_id = 'U1' AND version_no < ?
                """).params(points, version, version).update();
    }
    // #endregion
    static void early(Db db, int version, int points, Map<Integer, Integer> memory) {
        if (db.jdbc.sql("SELECT COUNT(*) FROM receipt WHERE event_id = ?").param("W" + version).query(Integer.class).single() > 0) return;      // 이미 받았으니 버림
        db.jdbc.sql("INSERT INTO receipt VALUES ('A', 'wallet', ?, '-')").param("W" + version).update(); memory.put(version, points);
        for (int have; (have = new Wallets(db).lockVersion()) >= 0 && memory.containsKey(have + 1); ) latestOnly(db, have + 1, memory.get(have + 1));
    }
}
