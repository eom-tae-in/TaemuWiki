package ch03;

import static kit.Kit.*;

import java.sql.Connection;
import java.time.Instant;
import java.util.function.ToIntFunction;

/** 같은 요구를 세 가지로 만들고, 같은 조건에서 견줘요. 반납 100건, 원장이 잠깐 멈춘 상황이에요. */
public class ThreeVersions {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), BEFORE = CUT.minusMillis(1);
    static final ToIntFunction<Instant> POLICY = at -> at.isBefore(CUT) ? 200 : 300;

    /** 1. 반납 코드가 금액을 정하고, 한 트랜잭션에서 원장까지 써요. */
    static void direct(Connection db, String ride, Instant at) throws Exception {
        db.setAutoCommit(false);
        try {
            write(db, "INSERT INTO returned VALUES (?,?)", ride, at.toEpochMilli());
            int points = at.isBefore(CUT) ? 200 : 300;
            write(db, "INSERT INTO ledger VALUES (?, ?)", ride, points);
            db.commit();
        } finally { db.rollback(); db.setAutoCommit(true); }
    }

    //#region later
    /** 2. 금액은 정책에게 물어요. 트랜잭션은 그대로 하나예요. */
    static void split(Connection db, String ride, Instant at) throws Exception {
        db.setAutoCommit(false);
        try {
            write(db, "INSERT INTO returned VALUES (?,?)", ride, at.toEpochMilli());
            int points = POLICY.applyAsInt(at);
            write(db, "INSERT INTO ledger VALUES (?,?)", ride, points);
            db.commit();
        } finally { db.rollback(); db.setAutoCommit(true); }
    }

    /** 3. 반납은 할 일만 함께 적고 끝내요. 지급은 다른 트랜잭션이에요. */
    static void later(Connection db, String ride, Instant at) throws Exception {
        db.setAutoCommit(false);
        try {
            write(db, "INSERT INTO returned VALUES (?,?)", ride, at.toEpochMilli());
            write(db, "INSERT INTO todo VALUES (?,?)", ride, at.toEpochMilli());
            db.commit();
        } finally { db.rollback(); db.setAutoCommit(true); }
    }
    //#endregion

    static void payTodos(Connection db) throws Exception {
        for (var t : rows(db, "SELECT ride, at_ms FROM todo ORDER BY ride")) {
            var c = t.split(" \\| ");
            db.setAutoCommit(false);
            try {
                write(db, "INSERT INTO ledger VALUES (?, ?)", c[0], POLICY.applyAsInt(Instant.ofEpochMilli(Long.parseLong(c[1]))));
                write(db, "DELETE FROM todo WHERE ride = ?", c[0]);
                db.commit();
            } finally { db.rollback(); db.setAutoCommit(true); }
        }
    }

    interface Version { void close(Connection db, String ride, Instant at) throws Exception; }

    public static void main(String[] args) throws Exception {
        int[] w = {12, 11, 14, 12, 14};
        row(w, "만든 방법", "반납 저장", "멈춘 중 지급", "남은 할 일", "복구 뒤 지급", "원장 합계");
        measure(w, "직접 계산", ThreeVersions::direct);
        measure(w, "정책 분리", ThreeVersions::split);
        measure(w, "후속 처리", ThreeVersions::later);
    }

    static void measure(int[] w, String name, Version v) throws Exception {
        try (var db = h2("ch03" + name.hashCode())) {
            sql(db, "CREATE TABLE returned(ride VARCHAR(9) PRIMARY KEY, at_ms BIGINT)", "CREATE TABLE ledger(ride VARCHAR(9) PRIMARY KEY, points INT)", "CREATE TABLE todo(ride VARCHAR(9) PRIMARY KEY, at_ms BIGINT)");
            sql(db, "ALTER TABLE ledger RENAME TO ledger_away");                     // 원장이 멈춤
            for (int i = 1; i <= 100; i++) { int n = i; attempt(() -> { v.close(db, "R" + n, BEFORE); return ""; }); }
            attempt(() -> { payTodos(db); return ""; });
            String saved = one(db, "SELECT COUNT(*) FROM returned"), paid = one(db, "SELECT COUNT(*) FROM ledger_away"), wait = one(db, "SELECT COUNT(*) FROM todo");
            sql(db, "ALTER TABLE ledger_away RENAME TO ledger");                     // 복구
            payTodos(db);
            row(w, name, saved + "/100", paid + "건", wait + "건", one(db, "SELECT COUNT(*) FROM ledger") + "건", one(db, "SELECT COALESCE(SUM(points),0) FROM ledger") + "점");
        }
    }
}
