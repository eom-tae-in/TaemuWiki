package lab;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

/** 보상 지급 원장. guard가 참이면 "대여 하나에 지급 하나"를 DB의 기본키로 막아요. */
public final class Ledger implements AutoCloseable {
    public final Path file;
    private final boolean mine;

    public Ledger(boolean guard) throws Exception {
        file = Files.createTempFile("lab06-ledger-", ".db"); mine = true;
        try (var db = open(); var s = db.createStatement()) {
            s.execute("CREATE TABLE payout(ride TEXT NOT NULL" + (guard ? " PRIMARY KEY" : "") + ", points INTEGER NOT NULL, paid_by TEXT NOT NULL)");
        }
    }
    /** 다른 프로세스가 이미 만든 원장을 열어요. */
    public Ledger(Path file) { this.file = file; mine = false; }

    public Connection open() throws SQLException { return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath()); }

    /** 200점을 지급해요. 새로 지급했으면 참, 이미 지급한 대여라 막혔으면 거짓이에요. */
    public boolean pay(String ride, String who) throws SQLException {
        try (var db = open(); var s = db.prepareStatement("INSERT INTO payout VALUES (?, 200, ?) ON CONFLICT DO NOTHING")) {
            s.setString(1, ride); s.setString(2, who);
            return s.executeUpdate() == 1;
        }
    }

    public List<String> rows() throws SQLException {
        try (var db = open(); var r = db.createStatement().executeQuery("SELECT ride, paid_by FROM payout ORDER BY rowid")) {
            var out = new ArrayList<String>();
            while (r.next()) out.add(r.getString(1) + "←" + r.getString(2));
            return out;
        }
    }
    public int balance() throws SQLException { return 1000 + 200 * rows().size(); }

    @Override public void close() throws Exception { if (mine) Files.deleteIfExists(file); }
}
