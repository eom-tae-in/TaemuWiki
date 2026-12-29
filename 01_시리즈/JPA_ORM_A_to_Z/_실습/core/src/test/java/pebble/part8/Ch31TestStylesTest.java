package pebble.part8;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Function;

import pebble.LabTest;
import pebble.lab.LabData;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

/** 31장. 초록색 테스트가 실제 저장 성공을 증명할까? 일부러 틀린 구현을 다섯 가지 시험 방식에 넣어 봐요. */
@Import({Ch31TestStylesTest.Right.class, Ch31TestStylesTest.ForgotTransaction.class, Ch31TestStylesTest.NoLengthCheck.class, Ch31TestStylesTest.EveryTenant.class})
class Ch31TestStylesTest extends LabTest {

    interface Renamer { void rename(String stationId, String name); }          // A 지역 대여소의 이름을 바꿔요

    // #region implementations
    static class Right implements Renamer {   // 바른 구현
        private final StationRepository stations;
        Right(StationRepository stations) { this.stations = stations; }
        @Transactional public void rename(String id, String name) {
            if (name.length() > 40)
                throw new IllegalArgumentException("이름은 40글자까지예요");
            stations.findById(new StationId("A", id)).orElseThrow().rename(name);
        }
    }

    // #region forgot
    // 틀림: @Transactional을 빠뜨렸어요
    static class ForgotTransaction implements Renamer {
        private final StationRepository stations;
        ForgotTransaction(StationRepository stations) { this.stations = stations; }
        public void rename(String id, String name) {
            stations.findById(new StationId("A", id)).orElseThrow().rename(name);
        }
    }
    // #endregion

    // 틀림: 앞에 붙인 말 때문에 40글자를 넘겨요
    static class NoLengthCheck implements Renamer {
        private final StationRepository stations;
        NoLengthCheck(StationRepository stations) { this.stations = stations; }
        @Transactional public void rename(String id, String name) {
            stations.findById(new StationId("A", id)).orElseThrow()
                    .rename("[이름 변경 안내] ".repeat(5) + name);
        }
    }

    // 틀림: 지역을 확인하지 않고 모두 바꿔요
    static class EveryTenant implements Renamer {
        private final StationRepository stations;
        EveryTenant(StationRepository stations) { this.stations = stations; }
        @Transactional public void rename(String id, String name) {
            stations.findAll().stream().filter(s -> s.getId().getStationId().equals(id))
                    .forEach(s -> s.rename(name));
        }
    }
    // #endregion

    @Autowired Right right;
    @Autowired ForgotTransaction forgotTransaction;
    @Autowired NoLengthCheck noLengthCheck;
    @Autowired EveryTenant everyTenant;

    static final StationId S1 = new StationId("A", "S1");

    // --- 시험 방식 다섯 가지. 통과하면 돌아오고, 틀리면 예외를 던져요 ---------------------------

    // #region styles
    /** 가짜 저장소로 하는 단위 테스트 */
    private void unit(Function<StationRepository, Renamer> create) {
        Station station = new Station(S1, "가람역");
        StationRepository fake = mock(StationRepository.class);
        when(fake.findById(any())).thenReturn(Optional.of(station));
        when(fake.findAll()).thenReturn(List.of(station));
        create.apply(fake).rename("S1", "중앙역");
        assertThat(station.getNameKo()).endsWith("중앙역");
    }

    /** 되돌림: 테스트에 @Transactional을 붙인 것과 같아요. 끝나면 되돌려요 */
    private void inTestTransaction(Renamer renamer) {
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            renamer.rename("S1", "중앙역");
            assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
        });
    }

    /** 되돌림 + 비우기: flush와 clear를 더해 DB에서 다시 읽어요 */
    private void inTestTransactionWithFlush(Renamer renamer) {
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            renamer.rename("S1", "중앙역");
            em.flush();
            em.clear();
            assertThat(em.find(Station.class, S1).getNameKo()).endsWith("중앙역");
        });
    }

    // #region style-committed
    /** 진짜 커밋: 테스트는 트랜잭션을 열지 않아요. 새 트랜잭션의 JDBC로 읽어요 */
    private void committed(Renamer renamer) {
        renamer.rename("S1", "중앙역");
        assertThat(committedName("A", "S1")).endsWith("중앙역");
    }

    /** 커밋 + 다른 행: 바뀌면 안 되는 행이 그대로인지도 봐요 */
    private void committedAndNothingElse(Renamer renamer) {
        renamer.rename("S1", "중앙역");
        List<String> all = SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForList("""
                select concat(tenant_id, '/', station_id, ' ', name_ko)
                from station order by tenant_id, station_id""", String.class)));
        assertThat(all)
                .containsExactly("A/S1 중앙역", "A/S2 도서관", "A/S3 시청", "A/S4 공원",
                        "B/S1 강변");
    }
    // #endregion
    // #endregion

    @Test @DisplayName("틀린 구현 세 가지를 어떤 시험이 잡아내나")
    void matrix() {
        Observation log = Observation.start("31-matrix");
        Map<String, Function<StationRepository, Renamer>> create = new LinkedHashMap<>();
        create.put("바른 구현", Right::new);
        create.put("트랜잭션 빠뜨림", ForgotTransaction::new);
        create.put("길이 초과", NoLengthCheck::new);
        create.put("모든 지역을 바꿈", EveryTenant::new);
        List<Renamer> beans = List.of(right, forgotTransaction, noLengthCheck, everyTenant);
        List<BiConsumer<Renamer, Function<StationRepository, Renamer>>> styles = List.of(
                (bean, make) -> unit(make), (bean, make) -> inTestTransaction(bean), (bean, make) -> inTestTransactionWithFlush(bean),
                (bean, make) -> committed(bean), (bean, make) -> committedAndNothingElse(bean));
        log.line("구현 | 가짜 저장소 | 되돌림 | 되돌림+비우기 | 진짜 커밋 | 커밋+다른 행");
        int row = 0;
        StringBuilder colors = new StringBuilder();
        for (var entry : create.entrySet()) {
            StringBuilder line = new StringBuilder(entry.getKey());
            for (var style : styles) {
                LabData.reset(jdbc);
                boolean green = true;
                try { style.accept(beans.get(row), entry.getValue()); } catch (RuntimeException | AssertionError e) { green = false; }
                line.append(" | ").append(green ? "초록" : "빨강");
                colors.append(green ? 'G' : 'R');
            }
            log.line("%s", line);
            colors.append(' ');
            row++;
        }
        log.save();
        assertThat(colors.toString().trim()).isEqualTo("GGGGG GGGRR GGRRR GGGGR");
    }

    @Test @DisplayName("되돌리는 시험에서 UPDATE가 나갔는지 센다")
    void sentUpdates() {
        Observation log = Observation.start("31-sent");
        inTestTransaction(right);
        log.line("되돌림:        UPDATE %d번, 끝난 뒤 표의 이름 %s", SqlTrace.count("update"), committedName("A", "S1"));
        SqlTrace.clear();
        inTestTransactionWithFlush(right);
        log.line("되돌림+비우기: UPDATE %d번, 끝난 뒤 표의 이름 %s", SqlTrace.count("update"), committedName("A", "S1"));
        SqlTrace.clear();
        committed(right);
        log.line("진짜 커밋:     UPDATE %d번, 끝난 뒤 표의 이름 %s", SqlTrace.count("update"), committedName("A", "S1")).save();
    }
}
