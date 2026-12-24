package cafe.order;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @Query("select o.id from Order o where o.status = cafe.order.OrderStatus.ORDERED and o.orderedAt < :before order by o.id limit 100")
    List<Long> findUnpaidBefore(Instant before);

    Optional<Order> findByIdAndMemberId(Long id, Long memberId);

    @EntityGraph(attributePaths = "member")
    Slice<Order> findAllByOrderByIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "member")
    Slice<Order> findByMemberIdOrderByIdDesc(Long memberId, Pageable pageable);
}
