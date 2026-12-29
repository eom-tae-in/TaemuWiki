package pebble.part7;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import jakarta.persistence.LockModeType;
import pebble.LabTest;
import pebble.bike.Bike;
import pebble.bike.BikeId;
import pebble.bike.BikeRepository;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.support.TransactionTemplate;

/** 26장. 다른 사용자가 먼저 변경했다면 누가 성공할까? */
@Import(Ch26VersionTest.Resilience.class)
class Ch26VersionTest extends LabTest {

    // #region retryable
    // @Retryable을 켜요
    @TestConfiguration(proxyBeanMethods = false) @EnableResilientMethods
    static class Resilience {
        @Bean HoldService holdService(BikeRepository bikes) {
            return new HoldService(bikes);
        }
    }

    static class HoldService {
        private final BikeRepository bikes;
        // 시도마다 어떤 트랜잭션이었나 적어요
        static final java.util.List<Object> transactions = new java.util.ArrayList<>();
        static Runnable disturb = () -> {};
        HoldService(BikeRepository bikes) { this.bikes = bikes; }

        @Retryable(includes = OptimisticLockingFailureException.class, maxRetries = 2,
                delay = 20)
        @Transactional
        public void hold(BikeId id) {
            transactions.add(TransactionAspectSupport.currentTransactionStatus());
            Bike bike = bikes.findById(id).orElseThrow();
            if (transactions.size() == 1) disturb.run();   // 첫 시도만 방해해요
            bike.hold();
        }   // 충돌은 커밋할 때 알게 돼요
    }
    // #endregion

    static final BikeId B17 = new BikeId("A", "B17"), B18 = new BikeId("A", "B18");

    @Autowired BikeRepository bikes;

    /** 다른 스레드의 새 트랜잭션에서 실행하고 커밋까지 기다려요. */
    private void someoneElse(Runnable work) {
        try { CompletableFuture.runAsync(() -> tx.executeWithoutResult(s -> work.run())).get(10, TimeUnit.SECONDS); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }

    private String committed(String bike) {
        return SqlTrace.verify(() -> tx.execute(s -> jdbc.queryForObject("select concat(bike_state, '·', version_no) from bike where tenant_id = 'A' and bike_id = ?", String.class, bike)));
    }

    static String root(Throwable e) { while (e.getCause() != null) e = e.getCause(); return e.getClass().getSimpleName() + ": " + e.getMessage(); }

    @Test @DisplayName("먼저 커밋한 쪽이 이기고, 늦은 쪽의 UPDATE는 0행이다")
    void conflict() {
        Observation log = Observation.start("26-conflict");
        Bike[] mine = new Bike[1];
        try {
            // #region conflict
            tx.executeWithoutResult(status -> {
                Bike bike = bikes.findById(B17).orElseThrow();   // 버전 7을 읽었어요
                // 그사이 다른 사람이 확보하고 커밋했어요
                someoneElse(() -> bikes.findById(B17).orElseThrow().hold());
                bike.hold();   // 내 객체는 아직 AVAILABLE이라 통과해요
                mine[0] = bike;
            });   // 커밋하려고 flush하는 순간 알게 돼요
            // #endregion
        } catch (OptimisticLockingFailureException e) {
            log.line("받은 예외 %s", e.getClass().getSimpleName());
        }
        log.line("실패한 내 객체 %s·%d", mine[0].getBikeState(), mine[0].getVersionNo()).line("DB의 실제 값   %s", committed("B17")).line("").sql().save();
        assertThat(committed("B17")).isEqualTo("HELD·8");
        assertThat(log.text()).contains("OptimisticLockingFailureException");
    }

    @Test @DisplayName("버전이 없으면 늦게 커밋한 쪽이 앞의 변경을 지운다")
    void lostUpdate() {
        Observation log = Observation.start("26-lost-update");
        StationId s1 = new StationId("A", "S1");
        // #region lost-update
        tx.executeWithoutResult(status -> {
            Station mine = em.find(Station.class, s1);   // "가람역"을 읽었어요
            someoneElse(() -> {
                Station theirs = em.find(Station.class, s1);
                theirs.rename(theirs.getNameKo() + " 3번 출구");
            });
            mine.rename(mine.getNameKo() + "(공사 중)");   // 옛 이름에 덧붙였어요
        });
        // #endregion
        log.line("최종 이름 %s", committedName("A", "S1")).sql().save();
        assertThat(committedName("A", "S1")).isEqualTo("가람역(공사 중)");
    }

    @Test @DisplayName("REPEATABLE READ에서 사라진 갱신을 막아 주는지는 DB마다 다르다")
    void lostUpdateByIsolation() {
        Observation log = Observation.start("26-isolation");
        StationId s1 = new StationId("A", "S1");
        TransactionTemplate repeatable = new TransactionTemplate(tx.getTransactionManager());
        repeatable.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        try {
            repeatable.executeWithoutResult(status -> {
                Station mine = em.find(Station.class, s1);
                someoneElse(() -> { Station theirs = em.find(Station.class, s1); theirs.rename(theirs.getNameKo() + " 3번 출구"); });
                mine.rename(mine.getNameKo() + "(공사 중)");
            });
            log.line("예외 없음");
        } catch (RuntimeException e) { log.line("%s", e.getClass().getSimpleName()).line("  %s", root(e)); }
        log.line("최종 이름 %s", committedName("A", "S1")).save();
    }

    // #region form
    // 화면이 처음 받았던 버전을 되돌려 보내요
    record HoldForm(String bikeId, int version) {}

    private void submit(HoldForm form) {
        Bike bike = bikes.findById(new BikeId("A", form.bikeId())).orElseThrow();
        if (bike.getVersionNo() != form.version())
            throw new OptimisticLockingFailureException("화면을 연 뒤에 바뀌었어요. 화면 "
                    + form.version() + ", 지금 " + bike.getVersionNo());
        // 바꾼 필드가 없어도 버전을 올려요
        em.lock(bike, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }
    // #endregion

    @Test @DisplayName("화면이 들고 있던 버전은 서버가 직접 비교해야 한다")
    void form() {
        Observation log = Observation.start("26-form");
        HoldForm opened = new HoldForm("B17", tx.execute(s -> bikes.findById(B17).orElseThrow().getVersionNo()));
        SqlTrace.clear();
        tx.executeWithoutResult(s -> submit(opened));
        log.line("첫 제출 뒤 %s", committed("B17")).sql();
        try { tx.executeWithoutResult(s -> submit(opened)); log.line("통과"); }
        catch (OptimisticLockingFailureException e) { log.line("같은 화면으로 한 번 더: %s", e.getMessage()); }
        log.save();
        assertThat(committed("B17")).isEqualTo("AVAILABLE·8");
    }

    @Test @DisplayName("비관 잠금은 먼저 온 쪽이 끝날 때까지 기다린 뒤 최신 값을 읽는다")
    void pessimistic() throws Exception {
        Observation log = Observation.start("26-pessimistic");
        CountDownLatch locked = new CountDownLatch(1);
        var first = CompletableFuture.runAsync(() -> tx.executeWithoutResult(s -> {
            bikes.findLocked(B17).orElseThrow().hold();
            locked.countDown();
            sleep(400);                                                     // 잠근 채 다른 일을 해요
        }));
        assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
        SqlTrace.clear();
        long start = System.nanoTime();
        String seen = tx.execute(s -> { Bike b = bikes.findLocked(B17).orElseThrow(); return b.getBikeState() + "·" + b.getVersionNo(); });
        long waited = (System.nanoTime() - start) / 1_000_000;
        first.get(5, TimeUnit.SECONDS);
        log.line("기다린 뒤 읽은 값 %s, 기다렸나 %s", seen, waited >= 200).line("");
        String thread = Thread.currentThread().getName();
        SqlTrace.events().stream().filter(e -> e.thread.equals(thread) && e.sql != null).forEach(e -> log.line("%s", e.sql));
        log.save();
        assertThat(seen).isEqualTo("HELD·8");
    }

    @Test @DisplayName("기다릴 시간을 정하는 방법은 DB마다 다른 SQL이 된다")
    void lockTimeouts() throws Exception {
        Observation log = Observation.start("26-lock-timeout");
        CountDownLatch locked = new CountDownLatch(1), done = new CountDownLatch(1);
        var holder = CompletableFuture.runAsync(() -> tx.executeWithoutResult(s -> {
            bikes.findLocked(B17);
            locked.countDown();
            await(done);
        }));
        assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
        try {
            for (var option : Map.of("0 (기다리지 않음)", 0, "1000 (1초)", 1000, "-2 (잠긴 행 건너뛰기)", -2).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
                SqlTrace.clear();
                long start = System.nanoTime();
                String result;
                try {
                    // #region timeout
                    int found = tx.execute(s ->
                            em.createQuery("select b from Bike b where b.id = :id",
                                    Bike.class)
                            .setParameter("id", B17)
                            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                            .setHint("jakarta.persistence.lock.timeout",
                                    option.getValue()).getResultList().size());
                    // #endregion
                    result = "결과 " + found + "건";
                } catch (RuntimeException e) { result = e.getClass().getSimpleName() + " / " + root(e).replaceAll("\n.*", ""); }
                long ms = (System.nanoTime() - start) / 1_000_000;
                log.line("[%s] 약 %d초: %s", option.getKey(), Math.round(ms / 1000.0), result);
                String thread = Thread.currentThread().getName();
                SqlTrace.events().stream().filter(e -> e.thread.equals(thread) && e.sql != null).forEach(e -> log.line("    %s", e.sql.replaceAll("^select .* from", "select … from")));
            }
        } finally { done.countDown(); }
        holder.get(5, TimeUnit.SECONDS);
        log.save();
    }

    @Test @DisplayName("조건부 UPDATE는 바뀐 행 수로 이긴 쪽을 알려 준다")
    void conditional() {
        Observation log = Observation.start("26-conditional");
        // #region conditional
        // AVAILABLE이고 버전이 7이면 HELD로
        int first = tx.execute(s -> bikes.holdIf(B17, 7));
        int second = tx.execute(s -> bikes.holdIf(B17, 7));
        // #endregion
        log.line("첫 번째 %d행, 두 번째 %d행, DB %s", first, second, committed("B17")).sql().save();
        assertThat(first).isEqualTo(1);
        assertThat(second).isZero();
    }

    @Test @DisplayName("잠그는 순서가 엇갈리면 교착이고, 새 트랜잭션으로 다시 하면 된다")
    void deadlock() throws Exception {
        Observation log = Observation.start("26-deadlock");
        CyclicBarrier both = new CyclicBarrier(2);
        // #region deadlock
        Runnable up = () -> tx.executeWithoutResult(s -> {
            bikes.findLocked(B17);
            meet(both);
            bikes.findLocked(B18);
        });
        Runnable down = () -> tx.executeWithoutResult(s -> {
            bikes.findLocked(B18);
            meet(both);
            bikes.findLocked(B17);
        });   // 반대 순서예요
        // #endregion
        var a = CompletableFuture.supplyAsync(() -> outcome(up));
        var b = CompletableFuture.supplyAsync(() -> outcome(down));
        String one = a.get(15, TimeUnit.SECONDS), two = b.get(15, TimeUnit.SECONDS);
        String failed = one.equals("성공") ? two : one;
        log.line("한쪽은 %s", one.equals("성공") ? one : two).line("한쪽은 %s", failed);
        log.save();
        assertThat(java.util.List.of(one, two)).contains("성공");
        assertThat(failed).isNotEqualTo("성공");
    }

    @Test @DisplayName("승인을 먼저 넣고 자전거를 바꾸면 MySQL에서는 외래키 때문에 교착이 난다")
    void foreignKeyDeadlock() throws Exception {
        Observation log = Observation.start("26-fk-deadlock");
        CyclicBarrier both = new CyclicBarrier(2);
        java.util.function.BiFunction<String, Integer, Runnable> approveFirst = (id, version) -> () -> tx.executeWithoutResult(s -> {
            // #region fk-deadlock
            // 자식 행을 넣고
            jdbc.update("insert into approval "
                    + "values ('A', ?, 'U1', 'APPROVE', ?, 'B17', ?)", id, "key-" + id,
                            version);
            meet(both);   // 상대도 자식 행을 넣었어요
            // 부모 행을 바꿔요
            jdbc.update("update bike set bike_state = 'HELD' where tenant_id = 'A' "
                    + "and bike_id = 'B17'");
            // #endregion
        });
        var a = CompletableFuture.supplyAsync(() -> outcome(approveFirst.apply("R1", 8)));
        var b = CompletableFuture.supplyAsync(() -> outcome(approveFirst.apply("R2", 9)));
        String one = a.get(15, TimeUnit.SECONDS), two = b.get(15, TimeUnit.SECONDS);
        log.line("한쪽은 %s", one.equals("성공") ? one : two).line("한쪽은 %s", one.equals("성공") ? two : one).save();
        assertThat(java.util.List.of(one, two)).contains("성공");
    }

    private static String outcome(Runnable work) {
        try { work.run(); return "성공"; } catch (RuntimeException e) { return e.getClass().getSimpleName() + "\n  " + root(e).lines().findFirst().orElse(""); }
    }

    @Test @DisplayName("재시도는 트랜잭션 바깥에서 해야 한다")
    void retry() {
        Observation log = Observation.start("26-retry");
        int[] calls = {0};
        Runnable disturbedHold = () -> {
            Station station = em.find(Station.class, new StationId("A", "S1"));
            Bike bike = bikes.findById(B17).orElseThrow();
            if (++calls[0] == 1) someoneElse(() -> em.lock(bikes.findById(B17).orElseThrow(), LockModeType.OPTIMISTIC_FORCE_INCREMENT));   // 첫 시도 때만 방해해요
            bike.hold();
            bikes.flush();
            assertThat(station).isNotNull();
        };
        // 트랜잭션 안에서 다시
        try {
            // #region retry-inside
            tx.executeWithoutResult(status -> {
                try { disturbedHold.run(); }
                // 같은 트랜잭션, 같은 영속성 컨텍스트예요
                catch (OptimisticLockingFailureException e) {
                    disturbedHold.run();
                }
            });
            // #endregion
            log.line("안에서 다시: 통과");
        } catch (RuntimeException e) { log.line("안에서 다시: %s", e.getClass().getSimpleName()); }
        log.line("  DB %s, 시도 %d번", committed("B17"), calls[0]);
        calls[0] = 0;
        // 트랜잭션 바깥에서 다시
        // #region retry-outside
        RetryTemplate retry = new RetryTemplate(RetryPolicy.builder()
                .includes(OptimisticLockingFailureException.class).maxRetries(2)
                .delay(java.time.Duration.ofMillis(20)).build());
        // 시도마다 새 트랜잭션이에요
        retry.invoke(() -> tx.executeWithoutResult(status -> disturbedHold.run()));
        // #endregion
        log.line("바깥에서 다시: 통과").line("  DB %s, 시도 %d번", committed("B17"), calls[0]).save();
        assertThat(committed("B17")).startsWith("HELD");
    }

    @Test @DisplayName("@Retryable은 @Transactional보다 바깥에서 돌아 시도마다 새 트랜잭션이다")
    void retryable(@Autowired HoldService service) {
        Observation log = Observation.start("26-retryable");
        HoldService.disturb = () -> someoneElse(() -> em.lock(bikes.findById(B17).orElseThrow(), LockModeType.OPTIMISTIC_FORCE_INCREMENT));
        service.hold(B17);
        log.line("시도 %d번, 서로 다른 트랜잭션 %d개, DB %s", HoldService.transactions.size(), new java.util.HashSet<>(HoldService.transactions).size(), committed("B17")).save();
        assertThat(HoldService.transactions).hasSize(2).doesNotHaveDuplicates();
        assertThat(committed("B17")).isEqualTo("HELD·9");
    }

    private static void meet(CyclicBarrier barrier) {
        try { barrier.await(5, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private static void await(CountDownLatch latch) {
        try { if (!latch.await(30, TimeUnit.SECONDS)) throw new IllegalStateException("너무 오래 기다렸어요"); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
