package ch37;

import static kit.Kit.*;

import java.sql.Connection;

/** 대여소 S1의 상태를 "새 번호만 남기기"로 받아요. 2번이 먼저, 1번이 나중에 와요. */
public class NewestOnly {
    static Connection db;
    //#region guard
    /** 지금 가진 번호보다 새것일 때만 덮어써요. */
    static void keepNewest(int version, String change) {
        write(db, "UPDATE station SET version = " + version + ", " + change
                + " WHERE id = 'S1' AND version < " + version);
    }
    //#endregion
    static String run(String first, String second) {
        sql(db, "DELETE FROM station", "INSERT INTO station VALUES('S1', 0, 5, false)");
        keepNewest(2, second); keepNewest(1, first);        // 거꾸로 도착
        return one(db, "SELECT bikes || '대, ' || CASE WHEN broken THEN '고장 있음' ELSE '고장 없음' END FROM station");
    }
    public static void main(String[] args) {
        db = h2("ch37n"); sql(db, "CREATE TABLE station(id VARCHAR(9), version INT, bikes INT, broken BOOLEAN)");
        int[] w = {18, 16, 16, 16}; row(w, "이벤트에 담은 것", "1번", "2번", "맞는 상태", "새 번호만 남기면");
        row(w, "전체 상태", "4대, 고장 있음", "3대, 고장 있음", "3대, 고장 있음", run("bikes = 4, broken = true", "bikes = 3, broken = true"));
        row(w, "바뀐 양", "-1대", "-1대", "3대, 고장 없음", run("bikes = bikes - 1", "bikes = bikes - 1"));
        row(w, "바뀐 칸만", "고장 있음", "3대", "3대, 고장 있음", run("broken = true", "bikes = 3"));
    }
}
