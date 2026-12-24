package shop;

import org.junit.jupiter.api.*;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.*;

import static org.junit.jupiter.api.Assertions.*;

// 컨테이너 하나를 클래스의 테스트 셋이 나눠 쓰고, 테스트끼리는 롤백으로 격리
@Testcontainers
@TestMethodOrder(MethodOrderer.MethodName.class)
class OrderRepositoryIT {
    @Container static final PostgreSQLContainer pg = new PostgreSQLContainer("postgres:16");
    Connection c;

    @BeforeAll static void schema() throws SQLException {
        try (Connection c = open(); Statement s = c.createStatement()) { s.execute("CREATE TABLE stock(id INT PRIMARY KEY, qty INT CHECK (qty >= 0))"); }
    }
    static Connection open() throws SQLException { return DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword()); }

    @BeforeEach void begin() throws SQLException {
        c = open(); c.setAutoCommit(false);
        System.out.println("   컨테이너 #" + Seen.number(pg.getContainerId()) + ", 시작할 때 행 " + count());
    }
    @AfterEach void rollback() throws SQLException { c.rollback(); c.close(); }

    int count() throws SQLException { try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT COUNT(*) FROM stock")) { r.next(); return r.getInt(1); } }
    void add(int id, int qty) throws SQLException {
        try (Statement s = c.createStatement()) { s.executeUpdate("INSERT INTO stock VALUES (" + id + ", " + qty + ") ON CONFLICT (id) DO UPDATE SET qty = stock.qty + EXCLUDED.qty"); }
    }

    @Test void a_업서트로_재고를_더한다() throws SQLException {
        add(1, 5); add(1, 3);
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("SELECT qty FROM stock WHERE id = 1")) { r.next(); assertEquals(8, r.getInt(1)); }
    }
    @Test void b_앞_테스트의_행은_없다() throws SQLException { assertEquals(0, count()); add(2, 1); assertEquals(1, count()); }
    @Test void c_음수_재고는_DB가_막는다() { assertEquals("23514", assertThrows(SQLException.class, () -> add(3, -1)).getSQLState()); }
}

class Seen {
    static final java.util.List<String> IDS = new java.util.ArrayList<>();
    static int number(String id) { if (!IDS.contains(id)) IDS.add(id); return IDS.indexOf(id) + 1; }
}
