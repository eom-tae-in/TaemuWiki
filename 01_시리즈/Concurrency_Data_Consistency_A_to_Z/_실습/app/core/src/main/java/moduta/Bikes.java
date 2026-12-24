package moduta;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface Bikes extends JpaRepository<Bike, Bike.Id> {
    // #region locked
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bike b where b.tenantId = :tenant and b.bikeId = :bike")
    Optional<Bike> findLocked(String tenant, String bike);
    // #endregion
}
