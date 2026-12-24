package moduta;

import static moduta.Each.*;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 보증금 100원을 돌려줘요. 키와 돈을 따로 커밋하면 그 사이에 멈췄을 때 어긋나요. */
class KeyApart {
    static JdbcClient jdbc; static TransactionTemplate tx; static boolean crash;
    static class Stopped extends RuntimeException { }

    static void saveKey(String key) { jdbc.sql("INSERT INTO seen_key VALUES (?)").param(key).update(); }
    static void refund() { jdbc.sql("UPDATE wallet SET amount = amount + 100").update(); }
    static void maybeStop() { if (crash) throw new Stopped(); }

    // #region orders
    static void keyFirst(String key) {
        saveKey(key);      // 커밋
        maybeStop();       // 여기서 멈추면?
        refund();          // 커밋
    }
    static void moneyFirst(String key) {
        refund();          // 커밋
        maybeStop();
        saveKey(key);      // 커밋
    }
    static void together(String key) {
        tx.executeWithoutResult(s -> {
            saveKey(key);
            refund();
            maybeStop();
        });                // 함께 커밋
    }
    // #endregion

    static String call(java.util.function.Consumer<String> work, boolean stop) {
        crash = stop;
        if (jdbc.sql("SELECT COUNT(*) FROM seen_key").query(Integer.class).single() > 0) return "이미 처리했어요";
        try { work.accept("k1"); return "성공"; }
        catch (Stopped e) { return "멈춤"; } catch (DuplicateKeyException e) { return "이미 처리했어요"; }
    }
    static int amount() { return jdbc.sql("SELECT amount FROM wallet").query(Integer.class).single(); }

    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            jdbc = s.app.getBean(JdbcClient.class); tx = new TransactionTemplate(s.app.getBean(PlatformTransactionManager.class));
            var orders = new java.util.LinkedHashMap<String, java.util.function.Consumer<String>>();
            orders.put("키를 먼저", KeyApart::keyFirst); orders.put("돈을 먼저", KeyApart::moneyFirst); orders.put("한 트랜잭션", KeyApart::together);
            for (var o : orders.entrySet()) {
                for (String q : new String[]{"DROP TABLE IF EXISTS seen_key", "DROP TABLE IF EXISTS wallet", "CREATE TABLE seen_key (idem_key VARCHAR(64) PRIMARY KEY)",
                        "CREATE TABLE wallet (id INTEGER PRIMARY KEY, amount INTEGER NOT NULL)", "INSERT INTO wallet VALUES (1, 0)"}) jdbc.sql(q).update();
                String first = call(o.getValue(), true); String second = call(o.getValue(), false);
                say("%s: 첫 요청 %s, 다시 보내니 %s, 돌려준 돈 %d원", o.getKey(), first, second, amount());
            }
            must(amount() == 100, "함께 커밋하면 100원");
        });
    }
}
