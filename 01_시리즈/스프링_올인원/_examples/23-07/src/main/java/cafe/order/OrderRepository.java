package cafe.order;

import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdAndMemberId(Long id, Long memberId);

    @EntityGraph(attributePaths = "member")
    Slice<Order> findAllByOrderByIdDesc(Pageable pageable);

    @EntityGraph(attributePaths = "member")
    Slice<Order> findByMemberIdOrderByIdDesc(Long memberId, Pageable pageable);
}
