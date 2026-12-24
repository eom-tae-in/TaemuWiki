package message.ch30;

import message.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.ProducerFactory;

import static org.junit.jupiter.api.Assertions.*;

/** 소비자가 두 일 사이에서 죽으면 무엇이 남는지 봐요. 죽는 것은 진짜 프로세스예요. */
@SpringBootTest(classes = MessageApp.class) @Import(Containers.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class OffsetOrderTests {
    @Autowired JdbcClient jdbc;
    @Autowired ProducerFactory<String, String> producers;
    Lane lane;
    @BeforeEach void start() throws Exception { Wallet.seed(jdbc); lane = new Lane(producers); lane.send("U1", Lane.event("E1", "R1", 200)); }
    @AfterEach void stop() { lane.close(); }

    void die(String order, String place) throws Exception {
        var end = Child.run("worker", lane.topic, lane.group, order, place);
        assertEquals(137, end.exit(), end.lines().toString());
        show("죽은 뒤");
    }
    void again(String order) throws Exception {
        var end = Child.run("worker", lane.topic, lane.group, order, "없음");
        assertEquals(0, end.exit(), end.lines().toString());
        end.lines().stream().filter(l -> l.startsWith("위치")).forEach(l -> System.out.println("  " + l));
        show("다시 켠 뒤");
    }
    void show(String when) throws Exception {
        System.out.printf("  %s: 적은 위치 %d, 끝 %d, %,d점%n", when, lane.committed(), lane.end(), Wallet.points(jdbc));
    }

    // #region order
    @Test void a_DB를_먼저_커밋하면_다시_받는다() throws Exception {
        die("DB_먼저", "DB_커밋하고_오프셋_전");
        again("DB_먼저");
        assertEquals(1_200, Wallet.points(jdbc));           // 두 번 받았지만 한 번 줬어요
    }
    @Test void b_위치를_먼저_적으면_잃는다() throws Exception {
        die("오프셋_먼저", "오프셋_적고_DB_전");
        again("오프셋_먼저");
        assertTrue(lane.done());                            // 위치는 끝까지 갔는데
        assertEquals(1_000, Wallet.points(jdbc));           // 보상은 없어요
    }
    // #endregion
}
