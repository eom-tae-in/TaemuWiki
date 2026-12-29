package pebble.measure;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import pebble.lab.JdbcSpy;
import pebble.lab.LabDb;
import pebble.lab.Variant;
import pebble.payment.PaymentAttempt;
import pebble.rental.Rental;
import pebble.station.Station;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실습 E만 쓰는 DB(pebble_measure)를 준비해요. 작은 실습 데이터는 건드리지 않아요.
 * SQL을 세는 실험은 traced()로, 시간을 재는 실험은 관측 도구를 뺀 plain()으로 해요.
 */
final class Lab {

    static final int POOL = 4;
    static final HikariDataSource pool = pool();
    static final JdbcTemplate jdbc = new JdbcTemplate(pool);
    static final TransactionTemplate tx = new TransactionTemplate(new DataSourceTransactionManager(pool));

    static {
        Flyway.configure().dataSource(pool).locations("classpath:db/migration").load().migrate();
        BigData.ensure(jdbc);
        analyze();
    }

    private Lab() {}

    private static HikariDataSource pool() {
        LabDb.Target t = LabDb.target("pebble_measure")
                .with(LabDb.isMySql() ? "rewriteBatchedStatements=true" : "reWriteBatchedInserts=true");
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(t.url());
        c.setUsername(t.user());
        c.setPassword(t.password());
        c.setMaximumPoolSize(POOL);
        return new HikariDataSource(c);
    }

    static void analyze() {                                        // 실행 계획이 옛 통계를 보지 않게 해요
        if (LabDb.isMySql()) jdbc.queryForList("analyze table station, rental, payment_attempt");
        else jdbc.execute("analyze");
    }

    static Variant plain(Map<String, Object> more) { return open(pool, more, "false"); }
    static Variant traced(Map<String, Object> more) { return open(JdbcSpy.wrap(pool), more, "true"); }

    private static Variant open(javax.sql.DataSource source, Map<String, Object> more, String statistics) {
        Map<String, Object> all = new HashMap<>(Map.of("jakarta.persistence.nonJtaDataSource", source,
                "hibernate.hbm2ddl.auto", "none", "hibernate.generate_statistics", statistics));
        all.putAll(more);
        return Variant.of(all, Station.class, Rental.class, PaymentAttempt.class);
    }

    // --- 인덱스 ---------------------------------------------------------------------------------

    static final String LIST_INDEX = "ix_rental_list";
    static final String PAY_INDEX = "ix_attempt_rental";

    // #region list-index
    static void createListIndex() {
        if (indexes("rental").toString().contains(LIST_INDEX)) return;
        jdbc.execute("create index " + LIST_INDEX
                + " on rental (tenant_id, station_id, ride_state,"
                + " started_utc, rental_id)");
        analyze();
    }
    // #endregion

    /** MySQL은 외래키를 만들 때 같은 열의 인덱스가 생겨서 더 만들지 않아요. */
    static void ensurePayIndex() {
        if (LabDb.isMySql() || indexes("payment_attempt").toString().contains(PAY_INDEX)) return;
        // #region pay-index
        jdbc.execute("create index " + PAY_INDEX + " on payment_attempt (tenant_id, rental_id)");
        // #endregion
        analyze();
    }

    static void drop(String table, String index) {
        if (!indexes(table).toString().contains(index + " ")) return;
        // MySQL은 목록 인덱스가 생기면 외래키용으로 저절로 만든 인덱스를 지워요. 되돌리려면 그것부터 다시 만들어야 해요
        if (LabDb.isMySql() && index.equals(LIST_INDEX) && !indexes(table).toString().contains("tenant_id (")) jdbc.execute("create index tenant_id on rental (tenant_id, station_id)");
        jdbc.execute(LabDb.isMySql() ? "drop index " + index + " on " + table : "drop index " + index);
        analyze();
    }

    static List<String> indexes(String table) {
        return LabDb.isMySql()
                ? jdbc.queryForList("select concat(index_name, ' (', group_concat(column_name order by seq_in_index separator ', '), ')') from information_schema.statistics where table_schema = database() and table_name = ? group by index_name order by index_name", String.class, table)
                : jdbc.queryForList("select indexname || ' ' || substring(indexdef from '\\(.*\\)') from pg_indexes where schemaname = current_schema() and tablename = ? order by indexname", String.class, table);
    }
}
