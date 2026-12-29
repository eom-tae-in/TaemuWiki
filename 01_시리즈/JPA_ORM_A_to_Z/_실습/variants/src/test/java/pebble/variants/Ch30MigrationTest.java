package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/** 30장. 스키마를 바꾸는 순서와 이름 규칙. */
class Ch30MigrationTest {

    private HikariDataSource pool;

    @BeforeEach void emptyDatabase() {
        LabDb.Target t = LabDb.target("pebble_migrate");            // 이관 실험만 쓰는 전용 DB예요
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(t.url());
        c.setUsername(t.user());
        c.setPassword(t.password());
        c.setMaximumPoolSize(3);
        pool = new HikariDataSource(c);
        flyway("base").clean();
        flyway("base").migrate();
    }

    @AfterEach void close() { pool.close(); }

    private Flyway flyway(String... folders) {
        return Flyway.configure().dataSource(pool).cleanDisabled(false)
                .locations(java.util.Arrays.stream(folders).map(f -> "classpath:db/ch30/" + f).toArray(String[]::new)).load();
    }

    private static String first(Throwable e) {
        return e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage()).lines().filter(l -> !l.isBlank()).limit(3).map(String::strip).reduce((a, b) -> a + " / " + b).orElse("");
    }

    @Test @DisplayName("이미 적용한 파일을 고치면 다음 실행이 멈춘다")
    void editedFile() {
        Observation log = Observation.start("30-edited");
        try { flyway("edited").migrate(); log.line("통과"); } catch (RuntimeException e) { log.line("%s", first(e)); }
        log.save();
        assertThat(log.text()).contains("checksum");
    }

    @Test @DisplayName("두 문장 중 둘째가 실패하면 MySQL에는 첫째가 남는다")
    void halfway() {
        Observation log = Observation.start("30-halfway");
        try { flyway("base", "halfway").migrate(); } catch (RuntimeException e) { log.line("이관 실패: %s", e.getClass().getSimpleName()); }
        JdbcTemplate jdbc = new JdbcTemplate(pool);
        String columns = String.join(", ", jdbc.queryForList("select column_name from information_schema.columns where table_name = 'notice' and table_schema in (" + (LabDb.isMySql() ? "database()" : "current_schema()") + ") order by ordinal_position", String.class));
        log.line("notice의 열: %s", columns);
        log.line("이력: %s", jdbc.queryForList("select concat('V', version, ' 성공=', success) from flyway_schema_history order by installed_rank", String.class));
        try { flyway("base", "halfway").migrate(); } catch (RuntimeException e) { log.line("다시 실행: %s", first(e).replaceAll("(.{170}).*", "$1…")); }
        log.save();
    }

    // #region versions
    // 지금 돌고 있는 앱: category를 몰라요
    @Entity(name = "OldNotice") @Table(name = "notice") static class OldNotice {
        @Id Long id;
        @Column(length = 40, nullable = false) String title;
        OldNotice() {}
        OldNotice(Long id, String title) { this.id = id; this.title = title; }
    }
    // 새로 배포할 앱
    @Entity(name = "NewNotice") @Table(name = "notice") static class NewNotice {
        @Id Long id;
        @Column(length = 40, nullable = false) String title;
        @Column(length = 20) String category;
        NewNotice() {}
        NewNotice(Long id, String title, String category) {
            this.id = id;
            this.title = title;
            this.category = category;
        }
    }
    // #endregion

    private String save(Object notice) {
        try (Variant v = Variant.of(Map.of("jakarta.persistence.nonJtaDataSource", pool, "hibernate.hbm2ddl.auto", "none"), notice.getClass())) {
            v.run(em -> em.persist(notice));
            return "저장 성공";
        } catch (RuntimeException e) { return "저장 실패 - " + Ch08EntityTest.root(e).replaceAll("(.{110}).*", "$1…"); }
    }

    @Test @DisplayName("옛 앱과 새 앱이 함께 도는 동안 둘 다 저장할 수 있어야 한다")
    void expand() {
        Observation log = Observation.start("30-expand");
        flyway("base", "sudden").migrate();
        log.line("[한 번에] 비어 있으면 안 되는 열을 추가").line("  옛 앱: %s", save(new OldNotice(2L, "옛 앱의 글")));
        flyway("base").clean();
        flyway("base", "expand").migrate();
        log.line("[나눠서] 비어 있어도 되는 열을 추가하고 있던 행을 채움")
           .line("  옛 앱: %s", save(new OldNotice(2L, "옛 앱의 글"))).line("  새 앱: %s", save(new NewNotice(3L, "새 앱의 글", "행사")));
        log.line("  표의 내용 %s", new JdbcTemplate(pool).queryForList("select concat(id, ' ', coalesce(category, '(빈 칸)')) from notice order by id", String.class)).save();
        assertThat(log.text()).contains("(빈 칸)");
    }

    @Test @DisplayName("연습문제 30: 빈 칸이 남은 채 NOT NULL로 바꾸면 실패한다")
    void tightenTooEarly() {
        Observation log = Observation.start("ex-30");
        flyway("base", "expand").migrate();
        save(new OldNotice(2L, "옛 앱의 글"));                                          // 채운 뒤에 옛 앱이 또 빈 칸을 남겼어요
        JdbcTemplate jdbc = new JdbcTemplate(pool);
        // #region ex30
        String tighten = LabDb.isMySql() ? "ALTER TABLE notice MODIFY category VARCHAR(20) NOT NULL"
                                         : "ALTER TABLE notice ALTER COLUMN category SET NOT NULL";
        // #endregion
        try { jdbc.execute(tighten); log.line("바로 조이기: 성공"); }
        catch (RuntimeException e) { log.line("바로 조이기: 실패 - %s", Ch08EntityTest.root(e).replaceAll("(.{110}).*", "$1…")); }
        jdbc.update("UPDATE notice SET category = '일반' WHERE category IS NULL");      // 옛 앱을 모두 내린 뒤 한 번 더 채워요
        jdbc.execute(tighten);
        log.line("다시 채우고 조이기: 성공").line("그 뒤에 옛 앱이 저장하면: %s", save(new OldNotice(3L, "옛 앱의 글"))).save();
        assertThat(log.text()).contains("바로 조이기: 실패").contains("저장하면: 저장 실패");
    }

    @Entity(name = "StationLog") static class StationLog { @Id Long id; String stationName; Integer feeKRW; }

    @Test @DisplayName("이름을 적지 않으면 전략이 정한다")
    void naming() {
        Observation log = Observation.start("30-naming");
        for (String strategy : List.of("org.hibernate.boot.model.naming.PhysicalNamingStrategyStandardImpl", "org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl")) {
            SqlTrace.clear();
            try (Variant v = Variant.of(Map.of("hibernate.physical_naming_strategy", strategy), StationLog.class)) {
                log.line("%s", strategy.replaceAll(".*[.]", ""));
                SqlTrace.events().stream().filter(e -> e.kind.equals("create")).forEach(e -> log.line("  %s", e.sql.replaceAll(" engine=.*", "")));
            }
        }
        log.save();
    }
}
