package pebble.measure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import pebble.lab.Observation;
import pebble.lab.Variant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 33장. 2만 건을 넣으며 네 가지를 하나씩만 바꿔요. 드라이버의 문장 합치기는 켜 뒀어요. */
class Ch33InsertTest {

    static final int ROWS = 20_000;

    @Entity(name = "Arrival") static class Arrival {
        @Id Long id;
        int amount;
        @Column(length = 100) String memo;
        Arrival() {}
        Arrival(long id) { this.id = id; this.amount = (int) (id % 1000); this.memo = "도착 기록 ".repeat(10); }
    }
    @Entity(name = "NumberedArrival") static class NumberedArrival {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        int amount;
        @Column(length = 100) String memo;
        NumberedArrival() {}
        NumberedArrival(long n) { this.amount = (int) (n % 1000); this.memo = "도착 기록 ".repeat(10); }
    }

    /** 한 번에 한 숫자만 바꿔요. 기준은 배치 100, 비우기 1,000, 트랜잭션 2만이에요. */
    record Setting(String name, boolean identity, int batch, int clearEvery, int commitEvery) {}

    @Test @DisplayName("배치, 비우기, 트랜잭션, ID를 하나씩 바꾼다")
    void oneAtATime() {
        Observation log = Observation.start("33-insert");
        log.line("바꾼 것 | 중앙값 ms (3회)");
        for (Setting s : List.of(
                new Setting("기준", false, 100, 1_000, ROWS),
                new Setting("배치 1 (묶지 않음)", false, 1, 1_000, ROWS),
                new Setting("배치 1,000", false, 1_000, 1_000, ROWS),
                new Setting("비우기 100마다", false, 100, 100, ROWS),
                new Setting("비우지 않음", false, 100, Integer.MAX_VALUE, ROWS),
                new Setting("커밋 100건마다", false, 100, 100, 100),
                new Setting("커밋 1,000건마다", false, 100, 1_000, 1_000),
                new Setting("ID를 IDENTITY로", true, 100, 1_000, ROWS))) {
            Map<String, Object> config = Map.of("jakarta.persistence.nonJtaDataSource", Lab.pool,
                    "hibernate.jdbc.batch_size", s.batch, "hibernate.generate_statistics", "false");
            try (Variant v = Variant.of(config, Arrival.class, NumberedArrival.class)) {
                double[] ms = new double[4];
                for (int run = 0; run < 4; run++) {
                    Lab.jdbc.execute("truncate table " + (s.identity ? "NumberedArrival" : "Arrival"));
                    long start = System.nanoTime();
                    insert(v, s);
                    ms[run] = (System.nanoTime() - start) / 1e6;
                }
                double median = IntStream.range(1, 4).mapToDouble(i -> ms[i]).sorted().toArray()[1];      // 첫 번은 준비 실행이에요
                log.line("%s | %,.0f", s.name, median);
                assertThat(Lab.jdbc.queryForObject("select count(*) from " + (s.identity ? "NumberedArrival" : "Arrival"), Integer.class)).isEqualTo(ROWS);
            }
        }
        log.save();
    }

    private static void insert(Variant v, Setting s) {
        try (EntityManager em = v.emf.createEntityManager()) {
            EntityTransaction tx = em.getTransaction();
            tx.begin();
            for (int i = 1; i <= ROWS; i++) {
                em.persist(s.identity ? new NumberedArrival(i) : new Arrival(i));
                if (i % s.clearEvery == 0) { em.flush(); em.clear(); }
                if (i % s.commitEvery == 0 && i < ROWS) { tx.commit(); tx.begin(); }
            }
            tx.commit();
        }
    }
}
