package pebble.part7;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import jakarta.persistence.EntityManager;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import pebble.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 24장. @Transactional이 있는데 왜 예상대로 롤백되지 않을까? */
@Import({Ch24RollbackTest.StationService.class, Ch24RollbackTest.Outer.class})
class Ch24RollbackTest extends LabTest {

    static boolean active() { return TransactionSynchronizationManager.isActualTransactionActive(); }

    // #region self
    @Service static class StationService {
        private final StationRepository stations;
        StationService(StationRepository stations) { this.stations = stations; }

        @Transactional
        public boolean rename(String id, String name) {
            stations.findById(new StationId("A", id)).orElseThrow().rename(name);
            return active();   // 이 순간 트랜잭션이 있나?
        }

        public boolean renameFromInside(String id, String name) {
            return rename(id, name);   // this.rename(…)이에요. 프록시를 지나지 않아요
        }
        // #endregion

        // #region exceptions
        @Transactional
        public void renameThenUnchecked(String name) {
            stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
            // RuntimeException의 자식
            throw new IllegalStateException("업무 규칙 위반");
        }

        // #region checked
        @Transactional
        public void renameThenChecked(String name) throws IOException {
            stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
            throw new IOException("파일을 읽지 못했어요");            // 검사 예외
        }
        // #endregion

        @Transactional(rollbackFor = IOException.class)
        public void renameThenCheckedWithRule(String name) throws IOException {
            renameThenChecked(name);
        }

        @Transactional
        public void renameThenSwallow(String name) {
            stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
            try { throw new IllegalStateException("업무 규칙 위반"); }
            catch (IllegalStateException e) { /* 로그만 남기고 넘어가요 */ }
        }
        // #endregion

        // #region flush-late
        @Transactional
        public String renameTooLong() {
            try {
                // 열은 40글자까지예요
                stations.findById(new StationId("A", "S1")).orElseThrow()
                        .rename("가".repeat(41));
                return "메서드 안에서는 예외가 없었어요";
            } catch (RuntimeException e) { return "여기서 잡았어요"; }
        }
        // #endregion

        // #region read-only
        // #region read-only-one
        @Transactional(readOnly = true)
        public String renameReadOnly(String name) {
            Station station = stations.findById(new StationId("A", "S1")).orElseThrow();
            station.rename(name);
            return station.getNameKo();
        }
        // #endregion

        @Transactional(readOnly = true)
        public void renameReadOnlyAndFlush(String name) {
            stations.findById(new StationId("A", "S1")).orElseThrow().rename(name);
            stations.flush();                                   // 직접 flush까지 했어요
        }

        @Transactional(readOnly = true)
        public void addReadOnly() {
            // 새 엔티티는?
            stations.save(new Station(new StationId("A", "S9"), "새 대여소"));
        }

        @Transactional(readOnly = true)
        public void addReadOnlyAndFlush() {
            stations.saveAndFlush(new Station(new StationId("A", "S9"), "새 대여소"));
        }
        // #endregion

        // #region two-saves
        public void renameTwoWithoutTransaction() {   // 서비스에 @Transactional이 없어요
            Station first = stations.findById(new StationId("A", "S1")).orElseThrow();
            Station second = stations.findById(new StationId("A", "S2")).orElseThrow();
            first.rename("중앙역");
            stations.save(first);   // 저장소의 트랜잭션 하나
            second.rename("가".repeat(41));
            stations.save(second);   // 저장소의 트랜잭션 또 하나. 여기서 실패해요
        }
        // #endregion
    }

    // #region outer
    @Service static class Outer {
        private final StationService inner;
        Outer(StationService inner) { this.inner = inner; }

        @Transactional
        public String catchInner() {
            try { inner.renameThenUnchecked("중앙역"); }
            catch (IllegalStateException e) { return "잡았으니 괜찮겠지?"; }
            return "";
        }
    }
    // #endregion

    @Autowired StationService service;
    @Autowired Outer outer;
    @Autowired StationRepository stations;

    @Test @DisplayName("밖에서 부르면 트랜잭션이 있고, 안에서 자기 메서드를 부르면 없다")
    void selfInvocation() {
        Observation log = Observation.start("24-self");
        log.line("주입받은 서비스의 클래스 %s, 프록시인가 %s", service.getClass().getSimpleName().replaceAll("CGLIB[$][$]\\w+", "CGLIB\\$\\$…"), AopUtils.isAopProxy(service));
        log.line("밖에서 rename           트랜잭션 %s, DB의 이름 %s", service.rename("S1", "중앙역"), committedName("A", "S1"));
        log.line("안에서 rename           트랜잭션 %s, DB의 이름 %s", service.renameFromInside("S2", "시립도서관"), committedName("A", "S2"));
        log.save();
        assertThat(committedName("A", "S1")).isEqualTo("중앙역");
        assertThat(committedName("A", "S2")).isEqualTo("도서관");
    }

    interface Risky { void run() throws Exception; }

    private void outcome(Observation log, String name, Risky work) {
        String thrown = "예외 없음";
        SqlTrace.clear();
        try { work.run(); } catch (Exception e) { thrown = e.getClass().getSimpleName(); }
        String end = SqlTrace.count("commit") > 0 ? "commit" : SqlTrace.count("rollback") > 0 ? "rollback" : "없음";
        log.line("%s 받은 예외 %-32s 끝 %-8s DB의 이름 %s", name, thrown, end, committedName("A", "S1"));
        resetNames();
    }

    private void resetNames() { SqlTrace.verify(() -> jdbc.update("update station set name_ko = '가람역' where tenant_id = 'A' and station_id = 'S1'")); }

    @Test @DisplayName("예외의 종류와 잡은 위치가 롤백을 정한다")
    void exceptions() {
        Observation log = Observation.start("24-exceptions");
        outcome(log, "런타임 예외        ", () -> service.renameThenUnchecked("중앙역"));
        outcome(log, "검사 예외          ", () -> service.renameThenChecked("중앙역"));
        outcome(log, "검사 예외 + 규칙   ", () -> service.renameThenCheckedWithRule("중앙역"));
        outcome(log, "안에서 잡음        ", () -> service.renameThenSwallow("중앙역"));
        outcome(log, "바깥에서 잡음      ", () -> outer.catchInner());
        log.save();
        assertThat(log.text()).contains("UnexpectedRollbackException");
    }

    @Test @DisplayName("메서드 안의 try-catch는 커밋할 때 나는 예외를 잡지 못한다")
    void commitStage() {
        Observation log = Observation.start("24-commit-stage");
        String inside = "";
        try { inside = service.renameTooLong(); log.line("돌아온 값 %s", inside); }
        catch (RuntimeException e) { log.line("부른 쪽에서 받은 예외 %s", e.getClass().getSimpleName()); }
        log.sql().save();
        assertThat(inside).isEmpty();
    }

    @Test @DisplayName("readOnly는 바꾼 값을 조용히 버리고, 쓰기 SQL을 보내면 거절당한다")
    void readOnly() {
        Observation log = Observation.start("24-read-only");
        log.line("메서드가 본 이름 %s, DB의 이름 %s", service.renameReadOnly("중앙역"), committedName("A", "S1")).sql().line("");
        attempt(log, "이름을 바꾸고 flush   ", () -> service.renameReadOnlyAndFlush("중앙역"));
        attempt(log, "새 대여소를 save       ", service::addReadOnly);
        attempt(log, "새 대여소를 saveAndFlush", service::addReadOnlyAndFlush);
        log.line("DB의 이름 %s, 대여소 수 %d", committedName("A", "S1"), SqlTrace.verify(stations::count)).save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역");
    }

    private void attempt(Observation log, String name, Risky work) {
        SqlTrace.clear();
        String result = "예외 없음";
        try { work.run(); } catch (Exception e) { result = e.getClass().getSimpleName() + "\n      " + root(e); }
        log.line("%s 쓰기 SQL %d개, %s", name, SqlTrace.count("insert") + SqlTrace.count("update"), result);
        SqlTrace.clear();
    }

    static String root(Throwable e) { while (e.getCause() != null) e = e.getCause(); return e.getClass().getSimpleName() + ": " + e.getMessage(); }

    @Test @DisplayName("서비스에 경계가 없으면 저장소마다 따로 커밋해서 반만 저장된다")
    void repositoryBoundary() {
        Observation log = Observation.start("24-two-saves");
        try { service.renameTwoWithoutTransaction(); } catch (RuntimeException e) { log.line("받은 예외 %s", e.getClass().getSimpleName()); }
        log.line("S1 %s, S2 %s", committedName("A", "S1"), committedName("A", "S2")).sql().save();
        assertThat(committedName("A", "S1")).isEqualTo("중앙역");
        assertThat(committedName("A", "S2")).isEqualTo("도서관");
    }
}
