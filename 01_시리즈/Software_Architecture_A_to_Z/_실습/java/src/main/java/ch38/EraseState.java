package ch38;

import static kit.Kit.*;

import java.sql.Connection;

/** 지금 상태의 표를 지우고, 남은 이벤트만으로 되살려 봐요. 버려도 되는 메모리 DB예요. */
public class EraseState {
    public static void main(String[] args) {
        var db = h2("ch38e");
        // 대여: 지금 상태가 진짜. 보낼 일은 알리려고 적은 것
        sql(db, "CREATE TABLE rental(id VARCHAR(9), rider VARCHAR(9), started_at VARCHAR(9), state VARCHAR(20))", "INSERT INTO rental VALUES('R1','U1','14:20','반납됨'),('R2','U2','14:50','타는 중')",
                "CREATE TABLE outbox(id INT, rental_id VARCHAR(9), rider VARCHAR(9), kind VARCHAR(20))", "INSERT INTO outbox VALUES(1,'R1','U1','반납됨')");
        // 지갑: 변경의 이력이 진짜. 잔액 표는 계산해 둔 것
        sql(db, "CREATE TABLE wallet_event(wallet VARCHAR(9), version INT, change INT, PRIMARY KEY(wallet, version))", "INSERT INTO wallet_event VALUES('U1',1,1000),('U1',2,200),('U1',3,300),('U2',1,1000),('U2',2,-400)",
                "CREATE TABLE balance(wallet VARCHAR(9), points INT)", "INSERT INTO balance VALUES('U1',1500),('U2',600)");
        say("[대여] 지우기 전  " + rows(db, "SELECT * FROM rental")); sql(db, "DELETE FROM rental");
        //#region fromOutbox
        sql(db, """
                INSERT INTO rental(id, rider, state)
                SELECT rental_id, rider, kind FROM outbox""");
        //#endregion
        say("[대여] 되살린 뒤  " + rows(db, "SELECT id, rider, COALESCE(started_at, '모름'), state FROM rental"));
        say("[지갑] 지우기 전  " + rows(db, "SELECT * FROM balance ORDER BY 1")); sql(db, "DELETE FROM balance");
        //#region fromHistory
        sql(db, """
                INSERT INTO balance
                SELECT wallet, SUM(change) FROM wallet_event GROUP BY wallet""");
        //#endregion
        say("[지갑] 되살린 뒤  " + rows(db, "SELECT * FROM balance ORDER BY 1"));
    }
}
