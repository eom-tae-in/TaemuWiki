package moduta;

import java.nio.file.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;

/** 7부 실습의 도구: 두 DB에 직접 연결해요. 부를 때마다 새 연결을 써요. */
class Db {
    static final java.util.Map<String, String> ALL = Service.DBS;
    final String name; final JdbcClient jdbc; final TransactionTemplate tx;
    Db(String name) { this(name, name.equals("mysql") ? 33307 : 35433); }
    Db(String name, int port) {
        this.name = name; String host = System.getenv().getOrDefault("MODUTA_DB_HOST", "localhost"); boolean mysql = name.equals("mysql");
        var source = new DriverManagerDataSource(mysql ? "jdbc:mysql://" + host + ":" + port + "/moduta?useSSL=false&allowPublicKeyRetrieval=true&connectionTimeZone=UTC" : "jdbc:postgresql://" + host + ":" + port + "/moduta",
                mysql ? "root" : "moduta", mysql ? "root" : "moduta");
        jdbc = JdbcClient.create(source); tx = new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    void run(String file) throws Exception {
        for (String s : Files.readString(Path.of(System.getProperty("moduta.sql"), file)).replaceAll("(?m)--.*$", "").split(";\\s*(\\n|$)")) if (!s.isBlank()) jdbc.sql(s.strip()).update();
    }
    String bike(String id) { return jdbc.sql("SELECT bike_state, version_no FROM bike WHERE tenant_id='A' AND bike_id=?").param(id).query((r, i) -> r.getString(1) + "·" + r.getInt(2)).single(); }
    int count(String table) { return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single(); }
    interface Body { void run(Db db) throws Exception; }
    static void each(Body body) throws Exception { for (var db : ALL.entrySet()) { System.out.println("[" + db.getValue() + "]"); body.run(new Db(db.getKey())); } }
    static void say(String format, Object... args) { System.out.printf("  " + format + "%n", args); }
    static void must(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
}
