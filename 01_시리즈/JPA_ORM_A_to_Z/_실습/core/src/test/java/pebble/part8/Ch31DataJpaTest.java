package pebble.part8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SpyConfig;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.transaction.AfterTransaction;
import org.springframework.test.context.transaction.BeforeTransaction;

/** 31장. @DataJpaTest는 저장소에 필요한 빈만 띄우고, 테스트마다 트랜잭션을 열었다가 되돌려요. */
@DataJpaTest
@Import(SpyConfig.class)
class Ch31DataJpaTest {

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) { LabDb.register(registry, "pebble_core"); }

    @Autowired StationRepository stations;
    private Observation log;

    @BeforeTransaction void start(TestInfo info) { log = Observation.start("31-datajpa-" + info.getTestMethod().orElseThrow().getName()); }

    // #region data-jpa-test
    @Test @DisplayName("저장하고 찾았는데 INSERT가 없다")
    void saved() {
        // 40글자까지인데요
        stations.save(new Station(new StationId("A", "S9"), "가".repeat(41)));
        assertThat(stations.findById(new StationId("A", "S9"))).isPresent();   // 초록!
    }

    @Test @DisplayName("flush를 부르면 DB의 판단까지 확인한다")
    void savedAndFlushed() {
        Station tooLong = new Station(new StationId("A", "S9"), "가".repeat(41));
        assertThrows(DataIntegrityViolationException.class,
                () -> stations.saveAndFlush(tooLong));
    }
    // #endregion

    @AfterTransaction void save() { log.sql().save(); }
}
