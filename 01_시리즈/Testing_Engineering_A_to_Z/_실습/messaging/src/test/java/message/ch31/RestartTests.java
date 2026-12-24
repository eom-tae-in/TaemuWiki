package message.ch31;

import broken.ch31.DirectReturn;
import message.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ProducerFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** D02. 반납부터 보상까지 가는 길에서 정말 죽이고 다시 켜요. */
@SpringBootTest(classes = MessageApp.class) @Import(Containers.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class RestartTests {
    @Autowired JdbcClient jdbc;
    @Autowired ReturnService desk;
    @Autowired ProducerFactory<String, String> producers;
    Lane lane;
    @BeforeEach void start() throws Exception { Wallet.seed(jdbc); lane = new Lane(producers); }
    @AfterEach void stop() { lane.close(); }

    void relay(String place) throws Exception { check(place, Child.run("relay", lane.topic, place)); }
    void worker(String place) throws Exception { check(place, Child.run("worker", lane.topic, lane.group, "DB_먼저", place)); }
    static void check(String place, Child.End end) { assertEquals(place.equals("없음") ? 0 : 137, end.exit(), end.lines().toString()); }
    void show(String when) throws Exception {
        System.out.printf("  %-7s 못 보낸 것 %d, Kafka에 %d, 받은 기록 %d, 지급 %d, %,d점%n", when, unsent(), lane.end(), Wallet.rows(jdbc, "inbox"), Wallet.rows(jdbc, "reward_grant"), Wallet.points(jdbc));
    }
    int unsent() { return jdbc.sql("SELECT COUNT(*) FROM outbox WHERE sent = FALSE").query(Integer.class).single(); }

    // #region orphan
    /** 보상이 정확히 하나가 아닌 반납을 찾아요. 비어 있어야 해요. */
    List<String> unpaid() {
        return jdbc.sql("""
                SELECT r.ride_id FROM ride_return r LEFT JOIN reward_grant g
                  ON g.tenant_id = r.tenant_id AND g.ride_id = r.ride_id
                 AND g.rider_id = r.rider_id AND g.rule_code = 'RETURN'
                 AND g.points = 200
                GROUP BY r.tenant_id, r.ride_id HAVING COUNT(g.ride_id) <> 1""")
                .query(String.class).list();
    }
    // #endregion

    // #region d02
    @ParameterizedTest(name = "릴레이: {0}, 소비자: {1}") @CsvSource(textBlock = """
            보내기_전,             없음
            확인받고_적기_전,      없음
            없음,                 DB_커밋하고_오프셋_전""")
    @DisplayName("a_죽었다가_다시_켜도_한_번만_준다")
    void a_restart(String relayDies, String workerDies) throws Exception {
        desk.giveBack("R1", "U1", "E1");
        relay(relayDies);
        if (!workerDies.equals("없음")) worker(workerDies);
        show("죽은 뒤");

        relay("없음");
        worker("없음");
        show("다시 켠 뒤");

        assertEquals(List.of(), unpaid());
        assertEquals(0, unsent());
        assertEquals(1_200, Wallet.points(jdbc));
    }
    // #endregion

    // #region direct
    @Test void b_적어_두지_않고_보내면_찾을_수_없다() throws Exception {
        check("보내기_전", Child.run(DirectReturn.class, lane.topic, "보내기_전"));
        relay("없음");
        worker("없음");
        show("다시 켠 뒤");
        assertEquals(List.of("R1"), unpaid());              // 반납은 있는데 보상이 없어요
    }
    // #endregion
}
