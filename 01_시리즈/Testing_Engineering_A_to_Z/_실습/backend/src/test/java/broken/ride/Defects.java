package broken.ride;

import bike.approval.ApprovalRepository;
import bike.reward.*;
import bike.ride.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 일부러 심은 결함. {@code -Ddefect=정각}처럼 하나를 골라요. ALL의 여섯 개는 43장의 표에 써요. */
@TestConfiguration(proxyBeanMethods = false)
public class Defects {
    public static final List<String> ALL = List.of("정각", "실행번호", "구간빠짐", "또보냄", "또지급", "지역");

    // #region round
    /** 정각에 한 구간을 더 세요. 00장의 그 결함이에요. */
    public static class RoundRule extends FeeRule {
        @Override protected int started(long over) {
            return over == 0 ? 0 : (int) (over / 600 + 1);
        }
    }
    // #endregion

    // #region run
    /** 실행할 때마다 새 번호를 만들어 키에 넣어요. 다시 돌리면 다른 줄이 돼요. */
    public static class RunLedger extends FeeLedger {
        public RunLedger(JdbcClient jdbc) { super(jdbc); oldTable(); }

        @Override public void charge(Ride r, int block) {
            String run = UUID.randomUUID().toString().substring(0, 8);
            jdbc.sql("""
                    INSERT INTO fee_charge
                      (tenant_id, ride_id, rule_version, block_no, won, run_id)
                    VALUES (?, ?, ?, ?, ?, ?)""")
                    .params(r.tenantId(), r.rideId(), FeeRule.VERSION, block,
                            FeeRule.WON, run).update();
        }
        // #endregion
        /** 고치기 전의 표. 실행 번호가 유일 키의 일부예요. */
        private void oldTable() {
            if (jdbc.sql("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'fee_charge' AND column_name = 'run_id'").query(Integer.class).single() > 0) return;
            for (String sql : List.of("ALTER TABLE fee_correction DROP FOREIGN KEY fee_correction_ibfk_1", "ALTER TABLE fee_charge ADD COLUMN run_id VARCHAR(8) NOT NULL DEFAULT ''",
                    "ALTER TABLE fee_charge DROP PRIMARY KEY, ADD PRIMARY KEY (tenant_id, ride_id, rule_version, block_no, run_id)")) jdbc.sql(sql).update();
        }
    }
    /** 지금 구간만 적어요. 정산이 한 번 쉬면 그 구간은 영영 비어요. */
    public static class LastBlockDesk extends FeeDesk {
        public LastBlockDesk(RideBook book, FeeRule rule, FeeLedger ledger) { super(book, rule, ledger); }
        @Override @Transactional public void settle(String tenant, String rideId, long now) {
            Ride ride = book.lock(tenant, rideId).orElseThrow();
            int due = rule.blocks(ride.startedAt(), ride.returnedAt(), now);
            if (due > 0) ledger.charge(ride, due);
            if (ride.returnedAt() != null) ledger.giveBackAfter(ride, due);
        }
    }
    /** 답이 없으면 물어보지 않고 또 열어요. */
    public static class AgainDesk extends UnlockDesk {
        public AgainDesk(Lock lock, RideBook book) { super(lock, book); }
        @Override protected Lock.Told send(String command, String bike) {
            var told = lock.open(command, bike);
            if (told.openedAt() == null) told = lock.open(command, bike);
            return told.openedAt() != null ? told : lock.ask(command);
        }
    }
    /** 이벤트 번호만 기억해요. 번호가 새것이면 같은 대여에도 또 줘요. */
    public static class EventOnlyDesk extends RewardDesk {
        private final JdbcClient jdbc;
        public EventOnlyDesk(JdbcClient jdbc) { super(jdbc); this.jdbc = jdbc; }
        @Override @Transactional public Told receive(RewardEvent e) {
            if (jdbc.sql("INSERT IGNORE INTO inbox VALUES (?, 'reward', ?, ?)").params(e.tenant(), e.eventId(), e.meaning()).update() == 0) return Told.SAME_EVENT;
            jdbc.sql("INSERT IGNORE INTO reward_grant VALUES (?, ?, ?, ?, ?)").params(e.tenant(), e.rideId(), e.rule(), e.rider(), e.points()).update();
            jdbc.sql("UPDATE wallet SET points = points + ?, version_no = version_no + 1 WHERE tenant_id = ? AND rider_id = ?").params(e.points(), e.tenant(), e.rider()).update();
            return Told.GRANTED;
        }
    }
    /** 같은 대여를 잠그지 않고 읽어요. */
    public static class NoLockBook extends RideBook {
        public NoLockBook(JdbcClient jdbc, ApprovalRepository approvals, Ids ids) { super(jdbc, approvals, ids); }
        @Override public Optional<Ride> lock(String tenant, String ride) { return find(tenant, ride); }
    }
    public static class MarkFirstRelay extends RewardRelay {
        private final RideOutbox outbox; private final RewardReader reader; private final RewardDesk desk;
        public MarkFirstRelay(RideOutbox outbox, RewardReader reader, RewardDesk desk) { super(outbox, reader, desk); this.outbox = outbox; this.reader = reader; this.desk = desk; }
        // #region first
        /** 보냈다고 먼저 적고 나서 보내요. 사이에서 죽으면 아무도 다시 안 보내요. */
        @Override public void deliver() {
            for (var row : outbox.unsent()) {
                outbox.markSent(row);
                desk.receive(reader.read(row.body()));
            }
        }
        // #endregion
    }
    /** 대여 번호만 보고 지역은 안 봐요. */
    public static class AnyTenantBook extends RideBook {
        public AnyTenantBook(JdbcClient jdbc, ApprovalRepository approvals, Ids ids) { super(jdbc, approvals, ids); }
        @Override public Optional<Ride> lock(String tenant, String ride) {
            return jdbc.sql("SELECT * FROM ride WHERE ride_id = ? ORDER BY tenant_id LIMIT 1 FOR UPDATE").param(ride).query(Ride.class).optional();
        }
    }

    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "정각") RoundRule round() { return new RoundRule(); }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "실행번호") RunLedger run(JdbcClient jdbc) { return new RunLedger(jdbc); }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "구간빠짐") LastBlockDesk last(RideBook b, FeeRule r, FeeLedger l) { return new LastBlockDesk(b, r, l); }
    /** 듣는 쪽이 둘이 되지 않게, 있던 것을 결함으로 바꿔 끼워요. */
    @Bean static BeanPostProcessor again(ObjectProvider<Lock> lock, ObjectProvider<RideBook> book) {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) { return bean instanceof UnlockDesk ? desk(lock.getObject(), book.getObject()) : bean; }
        };
    }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "또지급") EventOnlyDesk event(JdbcClient jdbc) { return new EventOnlyDesk(jdbc); }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "잠금없음") NoLockBook noLock(JdbcClient jdbc, ApprovalRepository a, Ids i) { return new NoLockBook(jdbc, a, i); }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "표시먼저") MarkFirstRelay first(RideOutbox o, RewardReader r, RewardDesk d) { return new MarkFirstRelay(o, r, d); }
    @Bean @Primary @ConditionalOnProperty(name = "defect", havingValue = "지역") AnyTenantBook any(JdbcClient jdbc, ApprovalRepository a, Ids i) { return new AnyTenantBook(jdbc, a, i); }

    /** 스프링 없이 도는 테스트에서 써요. */
    public static FeeRule rule() { return "정각".equals(System.getProperty("defect")) ? new RoundRule() : new FeeRule(); }
    public static UnlockDesk desk(Lock lock, RideBook book) { return "또보냄".equals(System.getProperty("defect")) ? new AgainDesk(lock, book) : new UnlockDesk(lock, book); }
}
