package pebble.variants;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.TableGenerator;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.annotations.UuidGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** 09장. ID를 언제 알게 되며 왜 성능에 영향을 줄까? */
class Ch09IdTest {

    @Entity(name = "ByIdentity") static class ByIdentity {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    }

    // #region sequence
    @Entity(name = "BySequence") static class BySequence {
        @Id
        @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "bySeq")
        @SequenceGenerator(name = "bySeq", sequenceName = "by_seq", allocationSize = 50)
        Long id;
    }
    // #endregion

    @Entity(name = "ByTable") static class ByTable {
        @Id
        @GeneratedValue(strategy = GenerationType.TABLE, generator = "byTable")
        @TableGenerator(name = "byTable", table = "id_table", allocationSize = 50)
        Long id;
    }

    @Entity(name = "ByAuto") static class ByAuto {
        @Id @GeneratedValue Long id;
    }

    // #region uuid
    @Entity(name = "ByUuid") static class ByUuid {
        @Id @GeneratedValue(strategy = GenerationType.UUID) UUID id;   // 무작위 UUID
    }

    @Entity(name = "ByUuid7") static class ByUuid7 {
        // 시간순 UUID. Hibernate 기능이에요
        @Id @UuidGenerator(style = UuidGenerator.Style.VERSION_7) UUID id;
    }
    // #endregion

    @Entity(name = "ByHand") static class ByHand {
        @Id Long id;
        ByHand() {}
        ByHand(Long id) { this.id = id; }
    }

    @Test @DisplayName("전략마다 다섯 건을 저장할 때 나가는 SQL")
    void fiveRows() {
        Observation log = Observation.start("09-strategies");
        var batch = Map.of("hibernate.jdbc.batch_size", "50");
        run(log, batch, "직접 정한 키", ByHand.class, i -> new ByHand((long) i));
        run(log, batch, "IDENTITY", ByIdentity.class, i -> new ByIdentity());
        if (!LabDb.isMySql()) run(log, batch, "SEQUENCE", BySequence.class, i -> new BySequence());
        run(log, batch, "TABLE", ByTable.class, i -> new ByTable());
        run(log, batch, "UUID", ByUuid.class, i -> new ByUuid());
        log.save();
    }

    private void run(Observation log, Map<String, ?> settings, String name, Class<?> type, java.util.function.IntFunction<Object> make) {
        try (Variant v = Variant.of(settings, type)) {
            SqlTrace.clear();
            long[] atPersist = new long[1];
            v.run(em -> {
                for (int i = 1; i <= 5; i++) em.persist(make.apply(i));
                atPersist[0] = SqlTrace.count("insert");
            });
            long all = SqlTrace.sqlCount();
            long inserts = SqlTrace.count("insert");
            log.line("%s: persist 5번 직후 INSERT 실행 %d번, 커밋까지 INSERT 실행 %d번, 번호를 얻는 SQL %d번",
                    name, atPersist[0], inserts, all - inserts);
        }
    }

    @Test @DisplayName("AUTO가 실제로 고른 방법")
    void auto() {
        Observation log = Observation.start("09-auto");
        SqlTrace.clear();
        try (Variant v = Variant.of(ByAuto.class)) {
            log.line("만들어진 것");
            SqlTrace.events().stream().filter(e -> e.kind.equals("create")).forEach(e -> log.line("  %s", e.sql));
            SqlTrace.clear();
            v.run(em -> { for (int i = 0; i < 3; i++) em.persist(new ByAuto()); });
            log.line("").line("세 건을 저장할 때").sql();
        }
        log.save();
    }

    @Test @DisplayName("시퀀스는 50개씩 미리 받아 온다")
    @EnabledIfSystemProperty(named = "pebble.db", matches = "postgres")
    void sequence() {
        Observation log = Observation.start("09-sequence");
        try (Variant v = Variant.of(BySequence.class)) {
            for (int run = 1; run <= 2; run++) {
                SqlTrace.clear();
                List<Long> ids = v.call(em -> {
                    BySequence a = new BySequence(), b = new BySequence(), c = new BySequence();
                    em.persist(a); em.persist(b); em.persist(c);
                    return List.of(a.id, b.id, c.id);
                });
                log.line("%d번째 트랜잭션: 받은 번호 %s", run, ids).sql().line("");
            }
        }
        log.save();
    }

    @Test @DisplayName("롤백해도 번호는 돌아오지 않는다")
    void gaps() {
        Observation log = Observation.start("09-gaps");
        try (Variant v = Variant.of(ByIdentity.class)) {
            // #region gaps
            Long first = v.call(em -> {
                ByIdentity x = new ByIdentity();
                em.persist(x);
                return x.id;
            });
            try {
                v.run(em -> {
                    em.persist(new ByIdentity());
                    throw new IllegalStateException("취소");
                });
            } catch (IllegalStateException expected) { /* 일부러 롤백했어요 */ }
            Long third = v.call(em -> {
                ByIdentity x = new ByIdentity();
                em.persist(x);
                return x.id;
            });
            // #endregion
            log.line("첫 저장 %d번, 롤백한 저장, 그다음 저장 %d번", first, third)
                    .line("표에 남은 행 %d개", v.check(Integer.class, "select count(*) from ByIdentity"));
        }
        log.save();
    }

    @Test @DisplayName("UUID 두 종류의 모양과 저장 타입")
    void uuid() {
        Observation log = Observation.start("09-uuid");
        try (Variant v = Variant.of(ByUuid.class, ByUuid7.class)) {
            v.run(em -> {
                for (int i = 0; i < 3; i++) em.persist(new ByUuid());
                for (int i = 0; i < 3; i++) em.persist(new ByUuid7());
            });
            List<UUID> random = v.call(em -> em.createQuery("select u.id from ByUuid u", UUID.class).getResultList());
            List<UUID> timed = v.call(em -> em.createQuery("select u.id from ByUuid7 u order by u.id", UUID.class).getResultList());
            log.line("무작위(버전 %d): %s", random.getFirst().version(), random.stream().map(u -> u.toString().substring(0, 13)).toList());
            log.line("시간순(버전 %d): %s", timed.getFirst().version(), timed.stream().map(u -> u.toString().substring(0, 13)).toList());
            log.line("열 타입: %s", v.check(String.class, "select data_type from information_schema.columns "
                    + "where lower(table_name) = 'byuuid' and lower(column_name) = 'id'"));
        }
        log.save();
    }
}
