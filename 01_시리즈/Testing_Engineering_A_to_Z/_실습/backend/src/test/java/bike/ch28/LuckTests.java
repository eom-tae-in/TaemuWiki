package bike.ch28;

import bike.*;
import bike.approval.ApproveCommand;
import bike.race.*;
import broken.ch28.UncheckedDesk;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;
import java.util.concurrent.*;

/** 결함이 있는 코드를 겹치게 하는 네 가지 방법. 100번 가운데 몇 번이나 결함이 드러나는지 세요. */
@SpringBootTest @Import({MySqlConfig.class, Meeting.Config.class, UncheckedDesk.class})
class LuckTests {
    static final ApproveCommand U1 = new ApproveCommand("A", "U1", "k1", "B17"), U2 = new ApproveCommand("A", "U2", "k2", "B17");
    @Autowired UncheckedDesk desk;
    @Autowired JdbcClient jdbc;
    interface Round { List<String> go() throws Exception; }

    @Test void 백_번_가운데_몇_번() throws Exception {
        count("차례로 부르기", () -> List.of(String.valueOf(desk.approve(U1)), Two.run(() -> desk.approve(U2), () -> desk.approve(U2)).get(0)));
        // #region ways
        count("5ms 늦게 보내기", () -> Two.run(
                () -> desk.approve(U1),
                () -> { Thread.sleep(5); return desk.approve(U2); }));

        var line = new CyclicBarrier(2);                    // 출발선에서만 만나요
        count("함께 출발하기", () -> Two.run(
                () -> { line.await(); return desk.approve(U1); },
                () -> { line.await(); return desk.approve(U2); }));

        count("읽은 뒤 만나기", () -> {
            Meeting.bothAfter("findById");                  // 둘 다 읽은 자리에서 만나요
            return Two.run(() -> desk.approve(U1), () -> desk.approve(U2));
        });
        // #endregion
    }
    void count(String name, Round round) throws Exception {
        int found = 0;
        for (int i = 0; i < 100; i++) {
            Meeting.none(); Seed.reset(jdbc);
            round.go();
            if (Seed.approvals(jdbc) == 2) found++;
        }
        Meeting.none();
        System.out.printf("  %s: 100번 중 %d번 드러남%n", name, found);
    }
}
