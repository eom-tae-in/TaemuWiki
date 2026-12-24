package moduta;

import java.time.*;
import org.springframework.boot.SpringApplication;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;

/** 예약 작업 하나가 든 작은 Spring Boot 앱. 27장에서 이 프로세스를 셋 띄워요. */
@Configuration @EnableScheduling
class Cron {
    static Db db; static boolean claim;
    // #region clock
    @Bean Clock clock() {                                // 운영에서는 systemUTC()
        return Clock.fixed(FeeTable.at("10:31:00"), FeeTable.SEOUL);
    }
    // #endregion
    @Bean Job job(Clock clock) { return new Job(clock); }

    static class Job {
        final Clock clock; Job(Clock clock) { this.clock = clock; }
        // #region job
        @Scheduled(cron = "*/2 * * * * *")               // 실습이라 2초마다 울려요
        void chargeAll() {
            if (claim && !claimed()) return;             // 이번 차례는 다른 Pod가 맡음
            new Charger(db).charge("R1", clock.instant());
            System.out.println("실행");
        }
        // #endregion
        private boolean claimed() {
            long tick = System.currentTimeMillis() / 2000;
            try { return db.jdbc.sql("INSERT INTO job_run VALUES (?, ?)").params(tick, ProcessHandle.current().pid()).update() == 1; }
            catch (org.springframework.dao.DuplicateKeyException e) { return false; }
        }
    }
    public static void main(String[] args) throws Exception {
        db = new Db(args[0]); claim = args[1].equals("claim");
        var app = new SpringApplication(Cron.class); app.setWebApplicationType(org.springframework.boot.WebApplicationType.NONE);
        app.setDefaultProperties(java.util.Map.of("logging.level.root", "off", "spring.main.banner-mode", "off"));
        app.run(); System.out.println("준비");
        System.in.read();                                                 // 부모가 닫을 때까지
        System.exit(0);
    }
}
