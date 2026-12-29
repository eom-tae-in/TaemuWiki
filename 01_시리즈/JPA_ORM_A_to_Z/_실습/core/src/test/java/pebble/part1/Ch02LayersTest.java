package pebble.part1;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.engine.spi.SessionImplementor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 02장. Repository 메서드에서 DB까지 누가 누구를 부를까? */
class Ch02LayersTest extends LabTest {

    @Autowired StationRepository stations;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired DataSource dataSource;

    @Test @DisplayName("주입받은 객체들의 실제 정체")
    void whoIsWho() {
        Observation log = Observation.start("02-who");
        log.line("StationRepository 빈의 클래스     %s", plain(stations.getClass().getName()));
        log.line("  JDK 프록시인가                  %s", AopUtils.isJdkDynamicProxy(stations));
        log.line("  프록시 뒤의 구현                %s", AopUtils.getTargetClass(stations).getName());
        log.line("트랜잭션 관리자                   %s", transactionManager.getClass().getName());
        log.line("EntityManagerFactory 뒤의 구현    %s",
                emf.unwrap(SessionFactoryImplementor.class).getClass().getName());
        log.line("주입받은 em의 클래스              %s", plain(em.getClass().getName()));
        tx.executeWithoutResult(s -> log.line("트랜잭션 안에서 em 뒤의 구현      %s",
                em.unwrap(SessionImplementor.class).getClass().getName()));
        log.line("DataSource 뒤의 구현              %s", hikari().getClass().getName());
        log.save();
    }

    private static String plain(String name) { return name.replaceAll("\\d+", "N"); }

    @Test @DisplayName("findById 한 번이 거쳐 가는 계층")
    void callStack() {
        Observation log = Observation.start("02-stack");
        SqlTrace.keepStack = true;
        try {
            stations.findById(new StationId("A", "S1"));
        } finally {
            SqlTrace.keepStack = false;
        }
        Map<String, String> layers = Map.of(
                "pebble.part1.", "우리 테스트 코드",
                "org.springframework.data.", "Spring Data JPA",
                "org.springframework.transaction.", "Spring 트랜잭션",
                "org.springframework.orm.", "Spring ORM",
                "org.hibernate.", "Hibernate ORM",
                "pebble.lab.JdbcSpy", "JDBC 경계 (관측 도구)");
        List<String> stack = new ArrayList<>(SqlTrace.lastStack);
        Collections.reverse(stack);                          // 바깥 호출부터 안쪽으로
        String current = null;
        List<String> group = new ArrayList<>();
        for (String frame : stack) {
            String layer = layers.entrySet().stream().filter(e -> frame.startsWith(e.getKey()))
                    .map(Map.Entry::getValue).findFirst().orElse(null);
            if (layer == null) continue;
            if (!layer.equals(current)) {
                print(log, current, group);
                group.clear();
                current = layer;
            }
            String[] parts = frame.split("\\.");
            group.add(parts[parts.length - 2].replaceAll("\\$.*", "") + "." + parts[parts.length - 1]);
        }
        print(log, current, group);
        log.line("").sql(true).save();
    }

    /** 한 계층의 첫 호출과 마지막 호출만 남겨요. 중간은 수십 단계라서 생략해요. */
    private static void print(Observation log, String layer, List<String> group) {
        if (layer == null) return;
        String first = group.getFirst();
        String last = group.getLast();
        log.line("%s: %s%s", layer, first, last.equals(first) || last.contains("lambda") ? "" : " … " + last);
    }

    private HikariDataSource hikari() {
        try {
            return dataSource.unwrap(HikariDataSource.class);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test @DisplayName("연결은 언제 빌리고 언제 돌려주나")
    void connectionLifetime() {
        Observation log = Observation.start(recordName());
        // #region connection
        tx.executeWithoutResult(status -> {
            mark(log, "트랜잭션 시작 직후");
            Station station = new Station(new StationId("A", "S9"), "새 대여소");
            mark(log, "Java 객체를 만든 직후");
            em.find(Station.class, new StationId("A", "S1"));
            mark(log, "첫 조회 직후");
        });
        mark(log, "트랜잭션이 끝난 직후");
        // #endregion
        log.save();
    }

    /** 늦게 빌리는 설정으로 다시 실행하는 Ch02LazyConnectionTest가 이름만 바꿔 써요. */
    protected String recordName() { return "02-connection"; }

    private void mark(Observation log, String when) {
        List<String> seen = SqlTrace.events().stream()
                .map(e -> e.isSql() ? e.kind.toUpperCase() : "[" + e.kind + "]").toList();
        log.line("%s: 트랜잭션 %s, 풀에서 빌려 간 연결 %d개, 그 사이 JDBC %s", when,
                TransactionSynchronizationManager.isActualTransactionActive() ? "있음" : "없음",
                hikari().getHikariPoolMXBean().getActiveConnections(),
                seen.isEmpty() ? "(없음)" : String.join(" ", seen));
        SqlTrace.clear();
    }

    @Test @DisplayName("저장소 메서드를 트랜잭션 없이 두 번 부르면 연결도 트랜잭션도 두 번이다")
    void repositoryOpensItsOwnTransaction() {
        Observation log = Observation.start("02-no-tx");
        // #region no-tx
        Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
        Station second = stations.findById(new StationId("A", "S1")).orElseThrow();
        log.line("first == second  %s", first == second);
        // #endregion
        log.sql(true);
        first.rename("바꿔도 소용없어요");
        log.line("").line("first의 이름을 바꾼 뒤 DB의 이름 = %s", committedName("A", "S1")).save();
        assertThat(first).isNotSameAs(second);
    }
}
