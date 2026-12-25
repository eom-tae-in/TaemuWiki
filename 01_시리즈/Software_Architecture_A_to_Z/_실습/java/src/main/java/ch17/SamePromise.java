package ch17;

import static kit.Kit.*;

import ch17.app.Rentals;
import ch17.out.JdbcRentals;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

/** 나가는 포트의 약속을 두 구현에 똑같이 물어요. 두 구현이 다른 점도 함께 적어요. */
public class SamePromise {
    public static void main(String[] args) throws Exception {
        int[] w = {30, 18, 18}; Instant at = FourWays.AT; row(w, "약속", "메모리", "JDBC(H2)");
        var stores = List.of(FourWays.memory(), FourWays.jdbc());
        row(w, "없는 대여는 비어 있음", stores.stream().map(s -> s.find("A", "R9").isEmpty() ? "지킴" : "어김").toArray()[0], stores.get(1).find("A", "R9").isEmpty() ? "지킴" : "어김");
        var race = new String[2]; for (int i = 0; i < 2; i++) race[i] = winners(stores.get(i), at) + "명 성공"; row(w, "스무 명이 동시에 닫기", race[0], race[1]);
        var other = new String[2]; for (int i = 0; i < 2; i++) other[i] = stores.get(i).find("B", "R1").orElseThrow().closedAt() == null ? "지킴" : "어김"; row(w, "다른 지역은 그대로", other[0], other[1]);
        var kept = new String[2]; for (int i = 0; i < 2; i++) kept[i] = at.equals(stores.get(i).find("A", "R1").orElseThrow().closedAt()) ? "지킴" : "어김"; row(w, "닫은 시각을 그대로 돌려줌", kept[0], kept[1]);
        say(""); say("[약속 밖의 차이]");
        var nano = Instant.parse("2026-03-31T14:59:59.999999Z"); var fine = List.of(FourWays.memory(), FourWays.jdbc()); var back = new String[2];
        for (int i = 0; i < 2; i++) { fine.get(i).closeIfOpen("A", "R1", nano); back[i] = fine.get(i).find("A", "R1").orElseThrow().closedAt().toString().substring(17); }
        row(w, "마이크로초까지 넣으면", back[0], back[1]);
        var ds = new DriverManagerDataSource("jdbc:h2:mem:ch17tx;DB_CLOSE_DELAY=-1"); var db = JdbcClient.create(ds); db.sql("CREATE TABLE rental(tenant VARCHAR(4), id VARCHAR(32), at_ms BIGINT)").update(); db.sql("INSERT INTO rental VALUES('A','R1',NULL)").update();
        var undo = List.of(FourWays.memory(), new JdbcRentals(db)); var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        for (int i = 0; i < 2; i++) { var s = undo.get(i); tx.executeWithoutResult(t -> { s.closeIfOpen("A", "R1", at); t.setRollbackOnly(); }); back[i] = s.find("A", "R1").orElseThrow().closedAt() == null ? "되돌아감" : "닫힌 채 남음"; }
        row(w, "닫은 뒤 트랜잭션을 되돌리면", back[0], back[1]);
    }
    static int winners(Rentals store, Instant at) throws Exception {
        var won = new AtomicInteger(); var gate = new CyclicBarrier(20);
        try (var pool = Executors.newFixedThreadPool(20)) { for (int i = 0; i < 20; i++) pool.submit(() -> { gate.await(); if (store.closeIfOpen("A", "R1", at)) won.incrementAndGet(); return null; }); }
        return won.get();
    }
}
