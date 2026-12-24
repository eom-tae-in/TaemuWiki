package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.junit.jupiter.api.Assertions.*;

/** 이미 중복이 쌓인 표에 새 유일 키를 걸어요. 본 표는 건드리지 않고 연습용 표 둘을 따로 만들어요. */
@SpringBootTest @RideTest
class KeyChangeTests {
    static final String NEW_KEY = "ALTER TABLE old_charge DROP PRIMARY KEY, ADD PRIMARY KEY (tenant_id, ride_id, block_no)";
    @Autowired JdbcClient jdbc;

    @BeforeEach void oldTable() {
        for (String sql : new String[]{
                "DROP TABLE IF EXISTS old_charge, surplus_charge",
                "CREATE TABLE old_charge (tenant_id VARCHAR(8), ride_id VARCHAR(24), block_no INTEGER, won INTEGER NOT NULL, run_id VARCHAR(8), PRIMARY KEY (tenant_id, ride_id, block_no, run_id))",
                "CREATE TABLE surplus_charge LIKE old_charge",
                "INSERT INTO old_charge VALUES ('A','R1',1,200,'run-1'), ('A','R1',1,200,'run-2'), ('A','R1',2,200,'run-2'), ('B','R1',1,200,'run-1')"}) jdbc.sql(sql).update();
    }
    @AfterEach void clean() { jdbc.sql("DROP TABLE old_charge, surplus_charge").update(); }

    @Test void 중복이_남아_있으면_새_키가_안_걸린다() {
        var refused = assertThrows(DuplicateKeyException.class, () -> jdbc.sql(NEW_KEY).update());
        System.out.println(refused.getMostSpecificCause().getMessage());
    }
    @Test void 남는_줄을_옮겨_적고_나서_키를_건다() {
        // #region move
        // 구간마다 하나만 남기고, 나머지는 돌려줄 목록으로 옮겨요
        jdbc.sql("""
                INSERT INTO surplus_charge SELECT o.* FROM old_charge o
                WHERE EXISTS (SELECT 1 FROM old_charge first
                    WHERE first.tenant_id = o.tenant_id
                      AND first.ride_id = o.ride_id
                      AND first.block_no = o.block_no
                      AND first.run_id < o.run_id)""").update();
        jdbc.sql("DELETE o FROM old_charge o JOIN surplus_charge s"
                + " USING (tenant_id, ride_id, block_no, run_id)").update();
        jdbc.sql(NEW_KEY).update();
        // #endregion
        assertEquals("A/R1/1/run-2", jdbc.sql("SELECT CONCAT_WS('/', tenant_id, ride_id, block_no, run_id) FROM surplus_charge").query(String.class).single());
        assertEquals(3, jdbc.sql("SELECT COUNT(*) FROM old_charge").query(Integer.class).single());
        System.out.println("돌려줄 목록 1줄(A/R1의 1구간, run-2), 원장 3줄, 새 키가 걸림");
    }
}
