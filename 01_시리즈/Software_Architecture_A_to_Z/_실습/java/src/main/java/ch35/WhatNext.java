package ch35;

import static kit.Kit.*;

import java.sql.DriverManager;
import kit.Ride;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import ride.rental.RentalReturned;

/** 진짜로 낸 오류를 보고 다음 일을 정해요. */
public class WhatNext {
    //#region decide
    static String decide(Throwable e) {
        return switch (e) {
            case null -> "확인하고 끝";
            case CannotGetJdbcConnectionException x -> "쉬었다가 다시";
            case TransientDataAccessException x -> "새 트랜잭션에서 다시";
            case DuplicateKeyException x -> "이긴 기록을 읽고 다시 판단";
            case IllegalStateException x -> "격리하고 사람에게";
            default -> "격리하고 사람에게";
        };
    }
    //#endregion
    interface Work { void run() throws Exception; }
    static void show(int[] w, String what, Work work) {
        Throwable e = null; try { work.run(); } catch (Throwable t) { e = t; }
        row(w, what, e == null ? "없음" : e.getClass().getSimpleName(), decide(e));
    }
    public static void main(String[] args) throws Exception {
        int[] w = {25, 33, 27}; row(w, "상황", "받은 오류", "다음 일");
        try (var ride = new Ride()) {
            var ok = new RentalReturned("A", "E1", "R1", "U1", "B17", Ride.BEFORE);
            show(w, "처음 도착", () -> ride.credits.post(ok)); show(w, "같은 것이 또 도착", () -> ride.credits.post(ok));
            show(w, "보상 DB가 꺼짐", () -> new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:tcp://127.0.0.1:1/none")).queryForObject("SELECT 1", Integer.class));
            var url = "jdbc:h2:mem:ch35n;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=200"; var db = new JdbcTemplate(new DriverManagerDataSource(url)); db.execute("CREATE TABLE t(id INT PRIMARY KEY)"); db.update("INSERT INTO t VALUES(1)");
            try (var other = DriverManager.getConnection(url)) { other.setAutoCommit(false); sql(other, "UPDATE t SET id = 1"); show(w, "잠금을 너무 오래 기다림", () -> db.update("UPDATE t SET id = 1")); }
            show(w, "두 소비자가 동시에 넣음", () -> db.update("INSERT INTO t VALUES(1)"));
            show(w, "같은 번호, 다른 내용", () -> ride.credits.post(new RentalReturned("A", "E1", "R1", "U9", "B17", Ride.BEFORE)));
            show(w, "약속과 다른 모양", () -> new RentalReturned("A", "E 2", "R1", "U1", "B17", Ride.BEFORE));
        }
    }
}
