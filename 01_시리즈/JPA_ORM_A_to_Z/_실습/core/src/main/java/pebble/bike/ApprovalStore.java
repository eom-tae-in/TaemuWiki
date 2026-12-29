package pebble.bike;

import java.util.Optional;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

/** 승인 기록을 넣고 찾아요. @Repository라서 DB 예외가 Spring의 예외로 바뀌어 나와요. */
@Repository
class ApprovalStore {

    private final EntityManager em;

    ApprovalStore(EntityManager em) { this.em = em; }

    // #region find-by-key
    /** 같은 요청이 이미 성공했는지 찾아요. 네 값이 모두 같아야 같은 요청이에요. */
    Optional<Approval> findByKey(String tenantId, String riderId, String idemKey) {
        return Optional.ofNullable(em.createQuery("""
                select a from Approval a
                where a.id.tenantId = :tenantId and a.riderId = :riderId
                  and a.operationName = :operation and a.idemKey = :idemKey""",
                          Approval.class)
                .setParameter("tenantId", tenantId).setParameter("riderId", riderId)
                .setParameter("operation", Approval.APPROVE)
                .setParameter("idemKey", idemKey)
                .getSingleResultOrNull());
    }
    // #endregion

    // #region add
    /** 바로 INSERT를 보내요. 키가 겹치면 커밋할 때가 아니라 여기서 알 수 있어요. */
    void add(Approval approval) {
        em.persist(approval);
        em.flush();
    }
    // #endregion
}
