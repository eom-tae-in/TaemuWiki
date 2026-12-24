package cafe.stock.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cafe.menu.store.Menu;
import cafe.support.PostgresContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import(PostgresContainer.class)
class StockRepositoryTest {
    @Autowired StockRepository stocks;
    @Autowired TestEntityManager em;
    @Autowired JdbcClient jdbc;
    private Long menuId;

    @BeforeEach
    void setUp() {
        menuId = em.persist(new Menu("아메리카노", 4_500)).id();
        em.persistAndFlush(new Stock(menuId, 3));
    }

    @Test
    void 있는_만큼만_뺀다() {
        assertThat(stocks.decrease(menuId, 3)).isEqualTo(1);
        assertThat(stocks.decrease(menuId, 1)).isZero();
    }

    @Test
    void 코드를_거치지_않아도_표가_음수를_막는다() {
        assertThatThrownBy(() -> jdbc.sql("update stock set quantity = -1 where menu_id = ?").param(menuId).update())
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("stock_quantity_check");
    }
}
