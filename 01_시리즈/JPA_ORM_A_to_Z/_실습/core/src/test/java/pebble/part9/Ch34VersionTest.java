package pebble.part9;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import pebble.lab.LabDb;
import pebble.lab.SqlTrace;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/** 34장. version 방식으로 T1~T7을 실행해요. */
@TestPropertySource(properties = "pebble.hold-by=version")
class Ch34VersionTest extends ApprovalScenarios {

    @Test @DisplayName("연습문제 34: 키의 유일 제약을 지우면 같은 키로 두 대가 확보된다")
    void withoutUniqueKey() {
        String name = SqlTrace.verify(() -> jdbc.queryForObject("""
                select constraint_name from information_schema.key_column_usage
                where table_name = 'approval' and column_name = 'idem_key' and table_schema = %s"""
                .formatted(LabDb.isMySql() ? "database()" : "current_schema()"), String.class));
        SqlTrace.verify(() -> { jdbc.execute("alter table approval drop " + (LabDb.isMySql() ? "index " : "constraint ") + name); return null; });
        try {
            log = pebble.lab.Observation.start("ex-34");
            meetOnce();
            Map<String, Reply> replies = race("요청1", () -> call("U1", "A", "B17", "k1"), "요청2", () -> call("U1", "A", "B18", "k1"));
            assertThat(replies.values()).extracting(Reply::status).containsExactly(201, 201);
            log.line("커밋된 자전거 %s", committed().replaceAll(", 승인.*", ""));
            log.line("같은 키의 승인 %d건", SqlTrace.<Integer>verify(() -> jdbc.queryForObject("select count(*) from approval where idem_key = 'k1'", Integer.class)));
            Reply again = record("다시 보냄", () -> call("U1", "A", "B17", "k1"));
            log.save();
            assertThat(again.status()).isZero();
            assertThat(committed()).startsWith("A/B17=HELD·8 A/B18=HELD·8");
        } finally {
            pebble.lab.LabData.reset(jdbc);
            SqlTrace.verify(() -> { jdbc.execute("alter table approval add constraint " + name + " unique (tenant_id, rider_id, operation_name, idem_key)"); return null; });
        }
        assertThat(List.of(name)).isNotEmpty();
    }
}
