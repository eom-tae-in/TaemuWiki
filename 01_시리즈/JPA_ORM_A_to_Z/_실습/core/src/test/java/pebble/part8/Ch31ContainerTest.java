package pebble.part8;

import static org.assertj.core.api.Assertions.assertThat;

import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/** 31장. 주소를 적지 않아도 되는 가장 짧은 모양이에요. 이미 띄워 둔 DB로 실행할 때(-PdbHost)는 건너뛰어요. */
@DisabledIfSystemProperty(named = "pebble.db.host", matches = ".+")
// #region container
@DataJpaTest
@Testcontainers
class Ch31ContainerTest {

    @Container @ServiceConnection   // 주소, 계정, 비밀번호를 Spring에 알려 줘요
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired StationRepository stations;
    @Autowired JdbcTemplate jdbc;

    @Test @DisplayName("Flyway가 만든 표에 저장하고 읽는다")
    void realDatabase() {
        stations.saveAndFlush(new Station(new StationId("A", "S1"), "가람역"));
        assertThat(jdbc.queryForObject("select version()", String.class))
                .startsWith("8.4");
        assertThat(jdbc.queryForObject("select name_ko from station", String.class))
                .isEqualTo("가람역");
    }
}
// #endregion
