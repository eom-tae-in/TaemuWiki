package pebble.variants;

import java.util.LinkedHashMap;
import java.util.Map;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 31장. 메모리 DB에서 초록이면 실제 DB에서도 초록일까? */
class Ch31H2Test {

    @Entity(name = "PromoCode") static class PromoCode { @Id @Column(length = 20) String code; PromoCode() {} PromoCode(String code) { this.code = code; } }

    @Test @DisplayName("대소문자만 다른 키를 H2는 받아 주고 MySQL은 거절한다")
    void letterCase() {
        Observation log = Observation.start("31-h2");
        Map<String, HikariDataSource> databases = new LinkedHashMap<>();
        HikariConfig h2 = new HikariConfig();
        h2.setJdbcUrl("jdbc:h2:mem:lab;MODE=MySQL;DB_CLOSE_DELAY=-1");              // "MySQL처럼" 동작하라고 했어요
        databases.put("H2 (MODE=MySQL)", new HikariDataSource(h2));
        databases.put(LabDb.isMySql() ? "MySQL 8.4" : "PostgreSQL 17", Variant.pool());
        databases.forEach((name, pool) -> {
            String result;
            try (Variant v = Variant.of(Map.of("jakarta.persistence.nonJtaDataSource", pool), PromoCode.class)) {
                v.run(em -> em.persist(new PromoCode("WELCOME")));
                v.run(em -> em.persist(new PromoCode("welcome")));
                result = "두 건 모두 저장";
            } catch (RuntimeException e) { result = "두 번째 저장 실패 - " + Ch08EntityTest.root(e).replaceAll("(.{90}).*", "$1…"); }
            log.line("%-16s %s", name, result);
        });
        databases.get("H2 (MODE=MySQL)").close();
        log.save();
    }
}
