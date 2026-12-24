package cafe.order;

import static org.assertj.core.api.Assertions.assertThat;

import cafe.member.Grade;
import cafe.member.Member;
import cafe.menu.MenuView;
import cafe.menu.store.Menu;
import cafe.support.PostgresContainer;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Import(PostgresContainer.class)
class OrderRepositoryTest {
    @Autowired OrderRepository orders;
    @Autowired TestEntityManager em;
    @Autowired EntityManagerFactory emf;

    @Test
    void 주문_30건_목록을_SQL_두_번으로_가져온다() {
        Member member = em.persist(new Member("태인", Grade.VIP));
        Menu menu = em.persist(new Menu("아메리카노", 4_500));
        IntStream.range(0, 30).forEach(i -> orders.save(
                Order.place(member, List.of(new OrderLine(new MenuView(menu.id(), menu.name(), menu.price()), 1)), (m, price) -> 0, Instant.EPOCH)));
        em.flush();
        em.clear();                                                  // 작업대를 치워야 진짜 SQL이 나가요
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        List<OrderView> views = orders.findByMemberIdOrderByIdDesc(member.id(), PageRequest.of(0, 20))
                .map(OrderView::from).getContent();

        assertThat(views).hasSize(20).allSatisfy(v -> assertThat(v.lines()).hasSize(1));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }
}
