package bike.ch23;

import bike.*;
import bike.list.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = Sql.ON) @Import(MySqlConfig.class)
class ListQueryTests {
    @Autowired ApprovalRows rows;
    @Autowired TestEntityManager em;
    @Autowired JdbcClient jdbc;

    // #region count
    /** 승인을 n건 넣고 목록을 만들 때 보낸 SQL 수를 세요. */
    int queries(int n, Function<String, List<ApprovalRow>> find) {
        fill(n);
        em.clear();                                     // 들고 있던 것이 있으면 안 읽어요
        Sql.since();
        var lines = find.apply("A").stream().map(ApprovalList::line).toList();
        assertThat(lines).hasSize(n);
        return Sql.since().size();
    }
    // #endregion

    // #region tests
    @Test void 자전거를_따로_읽는_목록() {
        int one = queries(1, rows::plain), many = queries(30, rows::plain);
        System.out.println("  1건이면 SQL " + one + "번, 30건이면 " + many + "번");
        assertThat(many).isEqualTo(one);                // 건수가 늘어도 그대로여야 해요
    }
    @Test void 자전거를_함께_읽는_목록() {
        int one = queries(1, rows::withBike), many = queries(30, rows::withBike);
        System.out.println("  1건이면 SQL " + one + "번, 30건이면 " + many + "번");
        assertThat(many).isEqualTo(one);
    }
    // #endregion

    void fill(int n) {
        jdbc.sql("DELETE FROM approval").update();
        jdbc.sql("DELETE FROM bike").update();
        for (int i = 1; i <= n; i++) {
            jdbc.sql("INSERT INTO bike VALUES ('A', ?, 'HELD', 8)").param("B" + i).update();
            jdbc.sql("INSERT INTO approval VALUES ('A', ?, 'U1', 'APPROVE', ?, ?, 8)").params("R%02d".formatted(i), "k" + i, "B" + i).update();
        }
    }
}
