package lab;

import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatusCode;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;

/** 자전거 잡기, 결제, 확정을 차례로 시켜요. 어디까지 했는지를 단계마다 DB에 적어요 */
@RestController @ConditionalOnProperty(name = "role", havingValue = "rental")
class Saga {
    record Row(int id, int bike, String user, int step, String state) {}
    static final Logger log = LoggerFactory.getLogger("lab.saga");
    final JdbcClient db; final RestClient http = RestClient.create(); @Value("${saga.die:-1}") int die;
    Saga(JdbcClient db) { this.db = db; }

    @PostMapping("/sagas/{id}") String start(@PathVariable int id, @RequestParam int bike, @RequestParam String user) {
        db.sql("INSERT INTO sagas VALUES (?, ?, ?, 0, '진행')").params(id, bike, user).update(); return "대여 " + id + " 접수";
    }
    @GetMapping("/sagas") List<Row> all() { return db.sql("SELECT * FROM sagas").query(Row.class).list(); }

    void to(Row s, int step, String state) {
        db.sql("UPDATE sagas SET step = ?, state = ? WHERE id = ?").params(step, state, s.id()).update();
        log.info("대여 {}  {}단계 {}", s.id(), step, state);
    }
    /** 끝나지 않은 것을 찾아 한 단계씩 나아가요. 막 켠 앱도 같은 길로 이어서 해요 */
    @Scheduled(fixedDelay = 200) void run() {
        for (Row s : db.sql("SELECT * FROM sagas WHERE state IN ('진행', '되돌림')").query(Row.class).list())
            try { if (s.state().equals("진행")) forward(s); else back(s); }
            catch (ResourceAccessException | HttpServerErrorException e) { log.info("대여 {}  다시 할게요: {}", s.id(), e.getClass().getSimpleName()); }
    }
    void forward(Row s) {
        try {
            switch (s.step()) {
                case 0 -> http.put().uri("http://bike:8080/holds/{id}?bike={b}", s.id(), s.bike()).retrieve().toBodilessEntity();
                case 1 -> http.put().uri("http://pay:8080/payments/{id}?user={u}&won=1500", s.id(), s.user()).retrieve().toBodilessEntity();
            }
        } catch (HttpClientErrorException e) { to(s, s.step(), "되돌림"); return; }      // 4xx: 다시 해도 안 돼요
        if (die == s.step()) App.die(s.step() + "단계를 부른 뒤, 적기 전");
        if (s.step() < 1) to(s, s.step() + 1, "진행"); else to(s, 2, "확정");
    }
    void back(Row s) {                                                                    // 한 일을 거꾸로 되돌려요
        if (s.step() == 1) http.delete().uri("http://bike:8080/holds/{id}", s.id()).retrieve().toBodilessEntity();
        if (s.step() > 0) to(s, s.step() - 1, "되돌림"); else to(s, 0, "취소");
    }
}
