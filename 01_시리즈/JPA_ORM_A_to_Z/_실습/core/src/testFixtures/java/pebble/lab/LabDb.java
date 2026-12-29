package pebble.lab;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.testcontainers.mysql.MySQLContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * 실습 DB를 준비해요. 기본은 Testcontainers가 띄우는 일회용 컨테이너예요.
 * -PdbHost=localhost를 주면 compose.yaml로 띄워 둔 DB를 써요.
 * 모듈마다 데이터베이스 이름을 따로 써서 서로의 데이터를 건드리지 않아요.
 */
public final class LabDb {

    public record Target(String kind, String url, String user, String password) {
        public boolean isMySql() { return kind.equals("mysql"); }

        /** URL 뒤에 드라이버 옵션을 덧붙여요. 예: with("rewriteBatchedStatements=true") */
        public Target with(String option) { return new Target(kind, url + "&" + option, user, password); }
    }

    private static final Map<String, Target> READY = new ConcurrentHashMap<>();
    private static MySQLContainer mysql;
    private static PostgreSQLContainer postgres;

    private LabDb() {}

    public static String kind() { return System.getProperty("pebble.db", "mysql"); }

    public static boolean isMySql() { return kind().equals("mysql"); }

    public static Target target(String database) {
        return READY.computeIfAbsent(database, LabDb::create);
    }

    /** Spring 테스트의 @DynamicPropertySource에서 불러요. */
    public static void register(DynamicPropertyRegistry registry, String database) {
        Target t = target(database);
        registry.add("spring.datasource.url", t::url);
        registry.add("spring.datasource.username", t::user);
        registry.add("spring.datasource.password", t::password);
        // 테스트 설정이 다르면 Spring이 애플리케이션을 따로 띄워 두어서, 저마다 연결 10개를 쥐면 DB의 한도를 넘겨요
        registry.add("spring.datasource.hikari.minimum-idle", () -> 1);
    }

    private static synchronized Target create(String database) {
        String host = System.getProperty("pebble.db.host");
        if (isMySql()) {
            String base;
            String rootPassword;
            if (host != null) {
                base = "jdbc:mysql://" + host + ":33306/";
                rootPassword = "root";
            } else {
                if (mysql == null) {
                    mysql = new MySQLContainer("mysql:8.4")
                            .withCommand("--character-set-server=utf8mb4", "--default-time-zone=+00:00");
                    mysql.start();
                }
                base = "jdbc:mysql://" + mysql.getHost() + ":" + mysql.getMappedPort(3306) + "/";
                rootPassword = mysql.getPassword();
            }
            String options = "?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
                    + "&allowPublicKeyRetrieval=true&useSSL=false"
                    + "&sessionVariables=innodb_lock_wait_timeout=10";          // 잠금을 10초 넘게 기다리지 않아요
            run(base + options, "root", rootPassword, "create database if not exists " + database);
            return new Target("mysql", base + database + options, "root", rootPassword);
        }
        String base;
        String user = "pebble";
        String password = "pebble";
        if (host != null) {
            base = "jdbc:postgresql://" + host + ":35432/";
        } else {
            if (postgres == null) {
                postgres = new PostgreSQLContainer("postgres:17")
                        .withUsername(user).withPassword(password).withDatabaseName("pebble");
                postgres.start();
            }
            base = "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/";
        }
        try {
            run(base + "pebble", user, password, "create database " + database);
        } catch (IllegalStateException alreadyExists) {
            if (!"42P04".equals(((SQLException) alreadyExists.getCause()).getSQLState())) throw alreadyExists;
        }
        return new Target("postgres", base + database + "?options=-c%20TimeZone=UTC%20-c%20lock_timeout=10s", user, password);
    }

    private static void run(String url, String user, String password, String sql) {
        try (Connection c = DriverManager.getConnection(url, user, password); Statement s = c.createStatement()) {
            s.execute(sql);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
