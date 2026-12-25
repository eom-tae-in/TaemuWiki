package proof;

import java.time.Instant;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.RideApp;
import ride.delivery.Relay;
import ride.rental.*;
import ride.rewards.Credits;
import static org.junit.jupiter.api.Assertions.*;
import static ride.rewards.Credits.Result.*;

@SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class FlowTest {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    static final Instant BEFORE = CUT.minusMillis(1);

    @Autowired ReturnBike returns;
    @Autowired PendingReturns pending;
    @Autowired Credits credits;
    @Autowired Relay relay;
    @Autowired @Qualifier("rentalDb") DataSource rentals;
    @Autowired @Qualifier("rewardDb") DataSource rewards;
    JdbcTemplate r, w;

    @BeforeEach
    void reset() {
        r = new JdbcTemplate(rentals);
        w = new JdbcTemplate(rewards);
        r.update("DELETE FROM outbox");
        r.update("DELETE FROM rental");
        w.update("DELETE FROM reward_ledger");
        w.update("DELETE FROM inbox");
        for (String tenant : new String[]{"A", "B"})
            r.update("""
                    INSERT INTO rental(tenant,rental_id,rider,bike)
                    VALUES(?,'R1','U1','B17')
                    """, tenant);
    }

    int balance(String tenant) {
        return w.queryForObject("""
                SELECT 1000 + COALESCE(SUM(points), 0) FROM reward_ledger
                WHERE tenant=? AND rider='U1'
                """, Integer.class, tenant);
    }

    int count(JdbcTemplate db, String query) {
        return db.queryForObject(query, Integer.class);
    }

    RentalReturned closeA() { return returns.close("A", "R1", "E1", BEFORE); }

    @Test
    void returnCommitsBeforeReward() {
        closeA();
        assertEquals(1, count(r, "SELECT COUNT(*) FROM rental WHERE at_ms IS NOT NULL"));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(1000, balance("A"));
        assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
        assertEquals(1200, balance("A"));
        assertEquals("v1", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
        assertTrue(relay.deliver("A","E1").isEmpty());
    }

    @Test
    void exactCutoffUsesNewPolicy() {
        returns.close("A", "R1", "E1", CUT);
        relay.deliver("A","E1");
        assertEquals(1300, balance("A"));
        assertEquals("v2", w.queryForObject("SELECT policy_version FROM reward_ledger", String.class));
    }

    @Test
    void sameReturnKeepsOriginalFact() {
        var first = closeA();
        assertEquals(first, returns.close("A","R1","E2",BEFORE));
        assertThrows(IllegalStateException.class, () -> returns.close("A","R1","E3",CUT));
        assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
    }

    @Test
    void sameLocalIdsStaySeparate() {
        closeA();
        returns.close("B","R1","E1",CUT);
        relay.deliver("A","E1");
        assertEquals(1000, balance("B"));
        assertTrue(pending.find("B","E1").isPresent());
        relay.deliver("B","E1");
        assertEquals(1200, balance("A"));
        assertEquals(1300, balance("B"));
    }

    @Test
    void outboxInsertFailureRollsBackRental() {
        r.update("""
                INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms)
                VALUES('A','E1','OTHER','U2','B2',0)
                """);
        assertThrows(DuplicateKeyException.class, this::closeA);
        assertEquals(0, count(r,"SELECT COUNT(*) FROM rental WHERE event_id IS NOT NULL"));
        assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
    }

    @Test
    void consumerUnavailableLeavesWorkPending() {
        closeA();
        var failing = new Relay(pending, event -> { throw new IllegalStateException("offline"); });
        assertThrows(IllegalStateException.class, () -> failing.deliver("A","E1"));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(1000, balance("A"));
        assertEquals(POSTED, relay.deliver("A","E1").orElseThrow());
        assertEquals(1200, balance("A"));
    }

    @Test
    void missingAckRedeliversWithoutRepaying() {
        var original = closeA();
        assertEquals(POSTED, credits.post(original));
        assertTrue(pending.find("A","E1").isPresent());
        assertEquals(SEEN_EVENT, relay.deliver("A","E1").orElseThrow());
        assertTrue(pending.find("A","E1").isEmpty());
        assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void differentIdSameReturnIsOneGrant() {
        closeA();
        relay.deliver("A","E1");
        var other = new RentalReturned("A","E2","R1","U1","B17",BEFORE);
        assertEquals(ALREADY_PAID, credits.post(other));
        assertEquals(2, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void conflictingFactsAreRejectedAndNewReceiptRollsBack() {
        closeA();
        relay.deliver("A","E1");
        for (String id : new String[]{"E1", "E2"}) {
            var bad = new RentalReturned("A",id,"R1","U9","B17",BEFORE);
            assertThrows(IllegalStateException.class, () -> credits.post(bad));
        }
        assertEquals(1, count(w,"SELECT COUNT(*) FROM inbox"));
        assertEquals(1, count(w,"SELECT COUNT(*) FROM reward_ledger"));
        assertEquals(1200, balance("A"));
    }

    @Test
    void noCrossDatabaseTable() {
        assertThrows(BadSqlGrammarException.class,
            () -> count(r, "SELECT COUNT(*) FROM reward_ledger"));
        assertThrows(BadSqlGrammarException.class,
            () -> count(w, "SELECT COUNT(*) FROM rental"));
    }

    @Test
    void competingClosuresLeaveOneFact() throws Exception {
        var gate = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> {
                gate.await(5,TimeUnit.SECONDS);
                return returns.close("A","R1","E1",BEFORE);
            });
            var b = pool.submit(() -> {
                gate.await(5,TimeUnit.SECONDS);
                return returns.close("A","R1","E2",BEFORE);
            });
            assertEquals(a.get(10,TimeUnit.SECONDS), b.get(10,TimeUnit.SECONDS));
            assertEquals(1, count(r,"SELECT COUNT(*) FROM outbox"));
        }
    }
}
