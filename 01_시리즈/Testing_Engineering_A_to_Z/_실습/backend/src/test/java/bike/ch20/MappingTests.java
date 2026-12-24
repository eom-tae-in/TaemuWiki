package bike.ch20;

import bike.*;
import bike.approval.BikeId;
import broken.ch20.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.transaction.BeforeTransaction;

import static org.assertj.core.api.Assertions.assertThat;

/** 상태가 저장되지 않는 결함을 세 테스트가 만나요. */
@DataJpaTest(showSql = false) @Import(MySqlConfig.class)
@ContextConfiguration(classes = OnlyBroken.class)
class MappingTests {
    @Autowired TestEntityManager em;
    @Autowired JdbcClient jdbc;
    final BikeId b17 = new BikeId("A", "B17");

    @BeforeTransaction void seed() { Seed.reset(jdbc); }

    // #region tests
    @Test void 바로_다시_찾는다() {
        em.find(LostBike.class, b17).hold();
        assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
    }
    @Test void flush하고_찾는다() {
        em.find(LostBike.class, b17).hold();
        em.flush();
        assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
    }
    @Test void flush하고_비우고_찾는다() {
        em.find(LostBike.class, b17).hold();
        em.flush();
        em.clear();                                     // 들고 있던 객체를 모두 놓아요
        assertThat(em.find(LostBike.class, b17).state()).isEqualTo("HELD");
    }
    // #endregion
}
