package cafe.member;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoginKeyRepository extends JpaRepository<LoginKey, Long> {

    @EntityGraph(attributePaths = "member")
    Optional<LoginKey> findByProviderAndProviderId(Provider provider, String providerId);
}
