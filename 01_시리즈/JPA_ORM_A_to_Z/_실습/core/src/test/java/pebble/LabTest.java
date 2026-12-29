package pebble;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import pebble.lab.LabData;
import pebble.lab.LabDb;
import pebble.lab.SpyConfig;
import pebble.lab.SqlTrace;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 모든 실험의 공통 준비예요. 클래스에 @Transactional을 일부러 붙이지 않았어요.
 * 테스트가 바깥 트랜잭션을 열어 버리면 "커밋된 뒤"를 확인할 수 없기 때문이에요.
 */
@SpringBootTest
@Import(SpyConfig.class)
public abstract class LabTest {

    // 현재 트랜잭션의 EntityManager로 연결해 주는 공유 프록시
    @Autowired protected EntityManager em;
    @Autowired protected EntityManagerFactory emf;
    @Autowired protected TransactionTemplate tx;
    @Autowired protected JdbcTemplate jdbc;

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        LabDb.register(registry, "pebble_core");
    }

    // #region reset-and-read
    @BeforeEach
    void resetData() { LabData.reset(jdbc); }

    /** 새 트랜잭션에서 JDBC로 직접 읽은 이름이에요. 영속성 컨텍스트를 거치지 않아요. */
    protected String committedName(String tenant, String station) {
        return SqlTrace.verify(() -> tx.execute(status -> jdbc.queryForObject(
                "select name_ko from station "
                        + "where tenant_id = ? and station_id = ?",
                String.class, tenant, station)));
    }
    // #endregion
}
