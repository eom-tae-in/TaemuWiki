package pebble.bike;

import java.util.Optional;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface BikeRepository extends JpaRepository<Bike, BikeId> {

    // #region lock
    @Lock(LockModeType.PESSIMISTIC_WRITE)           // 읽으면서 행을 잠가요
    @QueryHints(@QueryHint(                         // 3초까지만 기다려요
            name = "jakarta.persistence.lock.timeout", value = "3000"))
    @Query("select b from Bike b where b.id = :id")
    Optional<Bike> findLocked(@Param("id") BikeId id);
    // #endregion

    // #region snapshot
    record Snapshot(BikeState state, int versionNo) {}

    @Query("select b.bikeState, b.versionNo from Bike b where b.id = :id")  // 엔티티를 안 만들어요
    Optional<Snapshot> look(@Param("id") BikeId id);
    // #endregion

    // #region hold-if
    @Modifying
    @Query("""
            update Bike b
            set b.bikeState = HELD, b.versionNo = b.versionNo + 1
            where b.id = :id and b.bikeState = AVAILABLE
              and b.versionNo = :expectedVersion""")
    int holdIf(@Param("id") BikeId id,
               @Param("expectedVersion") int expectedVersion);
    // #endregion
}
