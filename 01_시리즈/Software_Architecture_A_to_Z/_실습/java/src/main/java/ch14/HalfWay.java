package ch14;

import static kit.Kit.*;

import java.util.concurrent.CompletableFuture;

/** 다른 사람이 읽을 수 있는 중간 상태. PostgreSQL의 진짜 트랜잭션 둘로 봐요. */
public class HalfWay {
    static void reset(java.sql.Connection db) {
        sql(db, "DROP TABLE IF EXISTS rental, outbox", "CREATE TABLE rental(id text PRIMARY KEY, closed_at timestamptz)", "CREATE TABLE outbox(rental_id text PRIMARY KEY)", "INSERT INTO rental VALUES('R1', NULL)");
    }
    static String look(java.sql.Connection db) { return (one(db, "SELECT closed_at IS NULL FROM rental").equals("t") ? "타는 중" : "반납됨") + ", 보낼 일 " + one(db, "SELECT count(*) FROM outbox") + "건"; }

    public static void main(String[] args) throws Exception {
        try (var a = pg(); var b = pg(); var eye = pg()) {
            reset(a); a.setAutoCommit(false); b.setAutoCommit(false);
            say("[한 커밋으로 묶은 판]");
            sql(a, "SELECT 1 FROM rental WHERE id='R1' FOR UPDATE", "UPDATE rental SET closed_at = '2026-03-31T14:59:59.999Z' WHERE id='R1'");
            say("가: 대여를 닫음(커밋 전)   → 다른 사람이 보면 %s", look(eye));
            //#region wait
            // 나: 같은 대여를 닫으려고 잠금을 기다려요. 앞 사람이 끝나면 최신 값을 읽어요.
            var second = CompletableFuture.supplyAsync(() ->
                    one(b, """
                        SELECT closed_at IS NOT NULL FROM rental
                         WHERE id = 'R1' FOR UPDATE"""));
            //#endregion
            nap(300); say("나: 같은 대여를 닫으려 함  → %s", second.isDone() ? "바로 읽음" : "기다리는 중");
            sql(a, "INSERT INTO outbox VALUES('R1')"); say("가: 보낼 일을 적음(커밋 전) → 다른 사람이 보면 %s", look(eye));
            a.commit(); say("가: 커밋                   → 다른 사람이 보면 %s", look(eye));
            say("나: 기다림이 끝나고 읽은 값 → 이미 닫혔나? %s. 그래서 새로 닫지 않아요", second.get().equals("t") ? "네" : "아니요"); b.rollback();

            a.setAutoCommit(true); reset(a); say("[두 번 커밋한 판]");
            sql(a, "UPDATE rental SET closed_at = '2026-03-31T14:59:59.999Z' WHERE id='R1'"); say("첫 커밋 뒤에 서버가 멈춤   → 다른 사람이 보면 %s", look(eye));
        }
    }
}
