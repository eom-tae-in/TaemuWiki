package moduta;

import java.net.http.HttpTimeoutException;

/** 자전거 확보 → 결제 → 잠금 열기. 못 열면 환불하고 자전거를 풀어요. 어디서 꺼져도 표를 보고 이어요. */
class Saga {
    final Db db; final Outside.Line pay, lock; String stopAt = "-";
    Saga(Db db, Outside.Line pay, Outside.Line lock) { this.db = db; this.pay = pay; this.lock = lock; }

    void start(String saga, String bike) {
        db.tx.executeWithoutResult(s -> {
            if (db.jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = ? AND bike_state = 'AVAILABLE'").param(bike).update() != 1) throw new IllegalStateException("BIKE_UNAVAILABLE");
            db.jdbc.sql("INSERT INTO ride_saga SELECT ?, bike_id, version_no, 'PAYING' FROM bike WHERE tenant_id = 'A' AND bike_id = ?").params(saga, bike).update();
        });
    }

    // #region step
    /** 지금 상태에 적힌 일을 하고, 끝난 것을 확인하면 다음 상태로 옮겨요. */
    void step(String id) throws Exception {
        int version = version(id);
        switch (state(id)) {
            case "PAYING" -> go(id, "PAYING", surely(pay, "P-" + id, version)
                    ? "OPENING" : "RELEASING");
            case "OPENING" -> go(id, "OPENING", surely(lock, "L-" + id, version)
                    ? "RIDING" : "REFUNDING");
            case "REFUNDING" -> go(id, "REFUNDING", surely(pay, "R-" + id, version)
                    ? "RELEASING" : "ASK_HUMAN");
            case "RELEASING" -> releaseBike(id, version);    // DB 한 트랜잭션
            default -> { }                               // 끝난 상태
        }
    }
    // #endregion

    // #region surely
    /** 같은 번호로 세 번까지 보내고, 그래도 모르면 앞으로도 못 하게 막아요. */
    private boolean surely(Outside.Line to, String command, int version)
            throws Exception {
        for (int i = 0; i < 3; i++) {
            try {
                String said = to.send(command, version);
                stop(command);                                           // 기록
                return said.equals("DONE");
            } catch (HttpTimeoutException e) { /* 모름. 같은 번호로 또 */ }
        }
        return to.cancel(command).equals("DONE");        // 그사이 됐을 수도 있어요
    }
    // #endregion

    private void releaseBike(String id, int version) {
        db.tx.executeWithoutResult(s -> {
            if (!go(id, "RELEASING", "CANCELLED")) return;
            db.jdbc.sql("UPDATE bike SET bike_state = 'AVAILABLE', version_no = version_no + 1 WHERE tenant_id = 'A' AND bike_id = (SELECT bike_id FROM ride_saga WHERE saga_id = ?) AND bike_state = 'HELD' AND version_no = ?").params(id, version).update();
        });
    }
    private boolean go(String id, String from, String to) { return db.jdbc.sql("UPDATE ride_saga SET saga_state = ? WHERE saga_id = ? AND saga_state = ?").params(to, id, from).update() == 1; }
    String state(String id) { return db.jdbc.sql("SELECT saga_state FROM ride_saga WHERE saga_id = ?").param(id).query(String.class).single(); }
    int version(String id) { return db.jdbc.sql("SELECT held_version FROM ride_saga WHERE saga_id = ?").param(id).query(Integer.class).single(); }
    void untilDone(String id) throws Exception { for (int i = 0; i < 6; i++) step(id); }
    private void stop(String command) { if (command.startsWith(stopAt)) { System.out.println("꺼짐 " + command); System.out.flush(); Runtime.getRuntime().halt(1); } }

    /** args: DB, 결제 주소, 잠금 주소, 이 명령의 답을 받자마자 꺼짐 */
    public static void main(String[] args) throws Exception {
        var s = new Saga(new Db(args[0]), new Outside.Line(args[1]), new Outside.Line(args[2])); s.stopAt = args[3]; s.start("S1", "B17"); s.untilDone("S1");
    }
}
