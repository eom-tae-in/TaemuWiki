package bike.approval;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface BikeRepository extends JpaRepository<Bike, BikeId> {
    // #region hold
    /** 빌릴 수 있고, 내가 본 버전 그대로일 때만 한 줄을 바꿔요. 돌려주는 수는 바뀐 줄 수예요. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Bike b set b.state = 'HELD', b.version = b.version + 1
            where b.id = :id and b.state = 'AVAILABLE' and b.version = :seen""")
    int hold(@Param("id") BikeId id, @Param("seen") int seenVersion);
    // #endregion

    // #region release
    /** 그 승인이 잡은 버전 그대로일 때만 풀어요. 옛 승인으로는 새 대여를 풀 수 없어요. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Bike b set b.state = 'AVAILABLE', b.version = b.version + 1
            where b.id = :id and b.state = 'HELD' and b.version = :held""")
    int release(@Param("id") BikeId id, @Param("held") int heldVersion);
    // #endregion
}
