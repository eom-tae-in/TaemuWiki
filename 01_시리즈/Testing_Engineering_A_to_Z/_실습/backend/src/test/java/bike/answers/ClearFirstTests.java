package bike.answers;

import bike.*;
import bike.approval.*;
import bike.list.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 연습문제 20과 23장의 과제. 비우고 나서 보내면 저장할 것이 사라져요. */
@DataJpaTest(showSql = false, properties = Sql.ON) @Import(MySqlConfig.class)
class ClearFirstTests {
    @Autowired ApprovalRepository items;
    @Autowired ApprovalRows rows;
    @Autowired TestEntityManager em;
    @Autowired JdbcClient jdbc;
    @BeforeEach void seed() { Seed.reset(jdbc); }

    @Test void 비우고_보낸다() {
        items.save(new Approval("R1", new ApproveCommand("A", "U1", "k1", "B17"), 8));
        System.out.println("  JDBC로 셈: " + Seed.approvals(jdbc));
        System.out.println("  JPA로 셈: " + items.count());
        items.save(new Approval("R2", new ApproveCommand("A", "U1", "k2", "B18"), 8));
        em.clear();
        em.flush();
        System.out.println("  비우고 보낸 뒤 JPA로 셈: " + items.count());
    }
    @Test void 서른_건이_자전거_한_대를_가리킨다() {
        for (int i = 1; i <= 30; i++) jdbc.sql("INSERT INTO approval VALUES ('A', ?, 'U1', 'APPROVE', ?, 'B17', ?)").params("R" + i, "k" + i, i).update();
        Sql.since();
        rows.plain("A").stream().map(ApprovalList::line).toList();
        System.out.println("  서른 건이 한 대를 가리키면 SQL " + Sql.since().size() + "번");
    }
}
