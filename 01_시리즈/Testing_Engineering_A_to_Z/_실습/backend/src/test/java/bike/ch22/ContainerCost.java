package bike.ch22;

import org.flywaydb.core.Flyway;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.mysql.MySQLContainer;

import java.sql.*;

/** 컨테이너가 뜬 때와 DB가 준비된 때, 깨끗하게 만드는 세 방법의 시간을 재요. */
public class ContainerCost {
    public static void main(String[] args) throws Exception {
        try (var early = new GenericContainer<>("mysql:8.4").withEnv("MYSQL_ROOT_PASSWORD", "root").withExposedPorts(3306)
                .waitingFor(Wait.forSuccessfulCommand("true"))) {
            // #region ready
            long t = now();
            early.start();                              // 컨테이너가 뜨기만 기다려요
            System.out.printf("컨테이너가 뜸: %.1f초%n", since(t));
            String url = "jdbc:mysql://localhost:" + early.getMappedPort(3306) + "/";
            System.out.println("바로 연결: " + (connects(url) ? "됨" : "실패"));
            while (!connects(url)) Thread.sleep(200);
            System.out.printf("연결되기까지: %.1f초%n", since(t));
            // #endregion
        }
        long t = now();
        try (var db = new MySQLContainer("mysql:8.4").withUsername("root").withPassword("root")) {
            db.start();
            System.out.printf("새 컨테이너: %.2f초%n", since(t));
            t = now();
            try (var c = DriverManager.getConnection(db.getJdbcUrl(), "root", "root"); var s = c.createStatement()) { s.execute("CREATE DATABASE fresh"); }
            String url = db.getJdbcUrl().replace("/test", "/fresh");
            Flyway.configure().dataSource(url, "root", "root").locations("db/migration", "db/mysql").load().migrate();
            System.out.printf("같은 컨테이너에 새 데이터베이스와 표: %.2f초%n", since(t));
            try (var c = DriverManager.getConnection(url, "root", "root"); var s = c.createStatement()) {
                t = now();
                for (int i = 0; i < 20; i++) for (String table : new String[]{"attempt_log", "approval", "bike"}) s.execute("DELETE FROM " + table);
                System.out.printf("같은 표에서 줄만 지우기: %.3f초%n", since(t) / 20);
            }
        }
    }
    static boolean connects(String url) { try (var c = DriverManager.getConnection(url, "root", "root")) { return true; } catch (SQLException e) { return false; } }
    static long now() { return System.nanoTime(); }
    static double since(long t) { return (System.nanoTime() - t) / 1e9; }
}
