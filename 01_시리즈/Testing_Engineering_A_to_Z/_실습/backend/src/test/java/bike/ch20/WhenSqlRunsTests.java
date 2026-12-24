package bike.ch20;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.transaction.*;

import javax.sql.DataSource;
import java.sql.*;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(showSql = false, properties = Sql.ON) @Import(MySqlConfig.class)
class WhenSqlRunsTests {
    @Autowired ApprovalRepository approvals;
    @Autowired TestEntityManager em;
    @Autowired JdbcClient jdbc;                         // 테스트와 같은 트랜잭션을 써요
    @Autowired DataSource db;

    final ApproveCommand k1 = new ApproveCommand("A", "U1", "k1", "B17");
    final Approval r1 = new Approval("R1", k1, 8);

    @BeforeTransaction void seed() { Seed.reset(jdbc); Sql.since(); }

    // #region steps
    @Test void 저장한_줄은_언제_들어가나() {
        after("save", () -> approvals.save(r1));
        after("findById", () -> approvals.findById(r1.getId()));
        after("flush", () -> em.flush());
        after("clear", () -> em.clear());
        after("findById", () -> approvals.findById(r1.getId()));
        TestTransaction.flagForCommit();
        after("commit", () -> TestTransaction.end());
    }
    // #endregion

    // #region after
    void after(String step, Runnable work) {
        work.run();
        System.out.printf("  %-8s | 보낸 SQL: %-15s | 다른 연결에 보이는 승인: %d건%n",
                step, Sql.brief(Sql.since()), seenByOthers());
    }

    /** 연결을 새로 하나 더 얻어서 세요. */
    int seenByOthers() {
        String sql = "SELECT COUNT(*) FROM approval";
        try (var other = db.getConnection(); var rows = other.createStatement().executeQuery(sql)) {
            rows.next();
            return rows.getInt(1);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
    // #endregion

    // #region who
    @Test void 누가_묻느냐에_따라_다르다() {
        approvals.save(r1);
        assertThat(Seed.approvals(jdbc)).isZero();      // JDBC로 물으면 아직 0건
        assertThat(approvals.count()).isEqualTo(1);     // JPA로 물으면 먼저 INSERT를 보내요
        assertThat(Seed.approvals(jdbc)).isEqualTo(1);  // 그래서 이제 1건
        System.out.println("  JPA가 보낸 SQL: " + Sql.brief(Sql.since()));
    }
    // #endregion
}
