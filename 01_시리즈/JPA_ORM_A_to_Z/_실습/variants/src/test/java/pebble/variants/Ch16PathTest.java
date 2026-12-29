package pebble.variants;

import java.util.List;
import java.util.Map;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 16장. 경로를 점으로 이어 쓰면 어떤 조인이 생길까? */
class Ch16PathTest {

    @Entity(name = "Rack") static class Rack { @Id Long id; String name; Rack() {} Rack(Long id, String name) { this.id = id; this.name = name; } }

    @Entity(name = "Cycle") static class Cycle {
        @Id Long id;
        @ManyToOne(fetch = FetchType.LAZY) Rack rack;             // 거치대 없이 길에 세워 둔 자전거는 null이에요
        Cycle() {}
        Cycle(Long id, Rack rack) { this.id = id; this.rack = rack; }
    }

    @Test @DisplayName("점으로 건너가면 안쪽 조인이 되어 행이 사라진다")
    void implicitJoin() {
        Observation log = Observation.start("16-path");
        try (Variant v = Variant.of(Rack.class, Cycle.class)) {
            v.run(em -> { Rack r = new Rack(1L, "정문"); em.persist(r); em.persist(new Cycle(1L, r)); em.persist(new Cycle(2L, null)); });
            // #region paths
            // 키까지만
            String onlyKey = "select c.id, c.rack.id from Cycle c order by c.id";
            // 이름까지
            String implicit = "select c.id, c.rack.name from Cycle c order by c.id";
            // 조인을 직접 써요
            String explicit = "select c.id, k.name from Cycle c left join c.rack k "
                    + "order by c.id";
            // #endregion
            int n = 1;
            for (String jpql : List.of(onlyKey, implicit, explicit)) {
                SqlTrace.clear();
                List<Object[]> rows = v.call(em -> em.createQuery(jpql, Object[].class).getResultList());
                log.line("%s 결과 %d행", new String[] {"키까지만", "이름까지", "조인을 직접 씀"}[n++ - 1], rows.size()).sql().line("");
            }
        }
        log.save();
    }

    @Test @DisplayName("표준에 없는 문법은 엄격 모드에서 거절된다")
    void compliance() {
        Observation log = Observation.start("16-standard");
        var strict = Map.of("hibernate.jpa.compliance.query", "true");
        // #region dialects
        Map<String, String> queries = new java.util.LinkedHashMap<>();
        queries.put("limit", "select c.id from Cycle c order by c.id limit 1");
        queries.put("filter", "select count(c) filter (where c.id > 1) from Cycle c");
        queries.put("엔티티끼리 on 조인",
                "select c.id from Cycle c join Rack k on k.id = c.id");
        queries.put("union", "select c.id from Cycle c union select k.id from Rack k");
        queries.put("id(c)", "select id(c) from Cycle c");
        // #endregion
        try (Variant loose = Variant.of(Rack.class, Cycle.class)) {
            try (Variant v = Variant.of(withNone(strict), Rack.class, Cycle.class)) {
                queries.forEach((name, jpql) -> log.line("%s: 기본 모드 %s, 엄격 모드 %s", name, ok(loose, jpql), ok(v, jpql)));
            }
        }
        log.save();
    }

    private static Map<String, String> withNone(Map<String, String> m) {
        var all = new java.util.HashMap<>(m);
        all.put("jakarta.persistence.schema-generation.database.action", "none");
        return all;
    }

    private static String ok(Variant v, String jpql) {
        try {
            v.call(em -> em.createQuery(jpql).getResultList());
            return "통과";
        } catch (RuntimeException e) {
            return "거절(" + Ch08EntityTest.root(e) + ")";
        }
    }
}
