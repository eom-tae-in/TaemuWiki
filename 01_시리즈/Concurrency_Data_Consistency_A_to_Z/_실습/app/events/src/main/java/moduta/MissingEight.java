package moduta;

import static moduta.Db.*;

/** 8번이 끝내 안 오면? 기다리는 한도를 두고, 기준이 되는 곳에서 다시 받아요. */
class MissingEight {
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("order.sql"); var w = new Wallets(db);
            w.change(9, -50); w.change(10, 30);
            say("9번과 10번만 도착: %s, 기다리는 것 %d개", w.now(), w.waiting()); Thread.sleep(1200);
            // #region overdue
            int late = db.jdbc.sql("""
                    SELECT COUNT(*) FROM wallet_change
                    WHERE applied = 0 AND arrived_at
                        < CURRENT_TIMESTAMP(6) - INTERVAL '1' SECOND
                    """).query(Integer.class).single();
            // #endregion
            say("1초 넘게 기다린 것: %d개. 알리고 기준 잔액을 다시 받음", late);
            say("기준: 버전 9, 1,150점. 받아들임 %s, 지금 %s, 기다리는 것 %d개", w.resync(9, 1150), w.now(), w.waiting()); must(w.now().equals("버전 10, 1,180점"), "10번까지");
            say("그 뒤 늦게 온 8번: %s, %s", w.change(8, 200), w.now()); must(w.now().equals("버전 10, 1,180점"), "두 번 더하지 않음");
        });
    }
}
