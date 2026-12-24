package bike.ch27;

import bike.*;
import bike.reward.*;
import bike.reward.RewardDesk.Told;
import broken.ch27.OneKeyDesk;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.*;
import java.util.function.Function;

import static bike.reward.RewardDesk.Told.*;
import static org.junit.jupiter.api.Assertions.*;

/** D01. {@code -Dreward=event}나 {@code -Dreward=work}면 키를 하나만 보는 결함으로 바꿔요. */
@SpringBootTest @Import(MySqlConfig.class)
class RewardEventTests {
    @Autowired RewardDesk desk;
    @Autowired JdbcClient jdbc;

    @BeforeEach void seed() { Seed.wallet(jdbc); }

    // #region d01
    static final List<RewardEvent> FOUR = List.of(
            event("E1", 200), event("E1", 200), event("E2", 200), event("E1", 900));

    @Test void 네_번_와도_점수는_한_번_는다() {
        var receive = underTest();

        var told = FOUR.stream().map(receive).toList();

        assertAll(() -> assertEquals(1_200, Seed.points(jdbc), "점수"),
                () -> assertEquals(
                        List.of(GRANTED, SAME_EVENT, SAME_WORK, CONFLICT), told));
    }
    @Test void 장부에도_알맞게_남는다() {
        FOUR.forEach(desk::receive);

        assertEquals(2, count("inbox"), "받은 이벤트");
        assertEquals(1, count("reward_grant"), "지급");
        assertEquals(1, count("event_conflict"), "사람이 볼 충돌");
    }
    // #endregion
    static RewardEvent event(String id, int points) { return new RewardEvent(id, 1, "A", "R1", "U1", "RETURN", points); }

    // #region version
    /** 결함: 규칙의 판을 업무 키에 넣어 보내요. */
    @Test void 규칙의_판이_달라도_보상은_한_번이다() {
        desk.receive(new RewardEvent("E1", 1, "A", "R1", "U1", "RETURN" + mark(1), 200));
        desk.receive(new RewardEvent("E2", 1, "A", "R1", "U1", "RETURN" + mark(2), 300));

        assertEquals(1_200, Seed.points(jdbc));
    }
    static String mark(int version) { return Boolean.getBoolean("version") ? "@" + version : ""; }
    // #endregion

    Function<RewardEvent, Told> underTest() {
        String broken = System.getProperty("reward");
        return broken == null ? desk::receive : new OneKeyDesk(jdbc, broken.equals("event"))::receive;
    }
    int count(String table) { return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single(); }
}
