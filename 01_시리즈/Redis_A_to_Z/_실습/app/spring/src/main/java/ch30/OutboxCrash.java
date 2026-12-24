package ch30;

import bike.approval.*;
import bike.outbox.*;
import bike.view.SharedCache;
import boot.Boot;
import lab.*;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;

import java.nio.file.*;

import static lab.Lab.*;

/** 승인이 커밋된 바로 그때 앱이 죽거나, Redis가 답을 안 하면? 남은 줄이 이어서 알려요. */
public class OutboxCrash {
    @Configuration public static class Names { @Bean @Primary Ids shortIds(org.springframework.jdbc.core.simple.JdbcClient db) { return () -> "R" + (db.sql("SELECT COUNT(*) FROM approval").query(Integer.class).single() + 1); } }
    static final String SEED = "INSERT INTO bike VALUES ('A','B17','AVAILABLE',7),('A','B18','AVAILABLE',7),('B','B17','AVAILABLE',7);\nINSERT INTO rider VALUES ('A','U1'),('A','U2')";
    static ConfigurableApplicationContext service(int port, Db db, boolean relay) {
        return Boot.start(port, db, bike.BikeApplication.class, "spring.main.sources=" + Names.class.getName(), "spring.data.redis.timeout=300ms", "spring.data.redis.connect-timeout=300ms", "bike.relay.on=" + relay);
    }
    /** 다른 프로세스로 켠 서비스. 승인하자마자 죽어요. */
    public static class DiesAfterCommit {
        public static void main(String[] a) {
            var app = service(Integer.parseInt(a[0]), Db.attach(a[1]), false);
            app.getBean(ApprovalService.class).approve(new ApprovalService.Command("A", "U1", "k1", "B17"));
            die();
        }
    }
    static void look(String when, Lab lab, Db db) {
        say("%s 원본 %s, 안 알린 일 %s건, Redis %s", pad(when, 26), db.one("SELECT CONCAT(version_no, ':', bike_state) FROM bike WHERE tenant_id='A' AND bike_id='B17'"), db.one("SELECT COUNT(*) FROM outbox WHERE published_at IS NULL"), lab.cmd().get("lab05:{A:B17}:snap"));
    }

    public static void main(String[] args) throws Exception {
        try (var lab = Lab.redis(); var db = Db.mysql("rd30o", 4).run(Files.readString(Path.of("app/service/src/main/resources/schema.sql"))).run(SEED)) {
            var guard = new Guard(lab.cmd()); guard.seed("A", "B17", 7); guard.fill("A", "B17", new Bikes.Snap(7, "AVAILABLE"));
            look("처음", lab, db);
            String code = ended(child(DiesAfterCommit.class, lab.port, db.schema)).split(":")[0];
            look("커밋 직후 앱이 죽음(" + code + ")", lab, db);
            try (var app = service(lab.port, db, false)) {
                var relay = app.getBean(OutboxRelay.class); var rides = app.getBean(ApprovalService.class); var cache = app.getBean(SharedCache.class);
                relay.once();
                look("새 앱이 남은 줄을 알림", lab, db);

                sh("docker", "pause", lab.container);
                Integer back = rides.giveBack("A", "B17", 8);                    // Redis가 멈춰도 원본의 일은 돼요
                Answer u2 = rides.approve(new ApprovalService.Command("A", "U2", "k3", "B17"));
                int moved = relay.once();
                sh("docker", "unpause", lab.container);
                say("Redis가 멈춘 동안: 반납해서 버전 %s, U2의 승인 %s, 알린 일 %d건", back, u2, moved);
                look("Redis가 돌아온 직후", lab, db);
                relay.once();
                look("다시 알린 뒤", lab, db);

                db.run("UPDATE outbox SET published_at = NULL");                 // 표시하기 전에 죽었다면 다시 보내요
                db.run("UPDATE outbox SET published_at = CURRENT_TIMESTAMP(3) WHERE version_no = 10");
                say("이미 알린 8과 9를 또 알리면: %d건 보냄", relay.once());
                look("또 알린 뒤", lab, db);
                check("10:HELD", lab.cmd().get("lab05:{A:B17}:snap"), "옛 버전이 못 이겨요");
            }
        }
    }
}
