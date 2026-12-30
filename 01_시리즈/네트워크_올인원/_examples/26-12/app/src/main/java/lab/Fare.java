package lab;

import java.lang.management.ManagementFactory;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@SpringBootApplication
@RestController
class Fare {
    static final String ME = System.getenv().getOrDefault("HOSTNAME", "fare");
    final JdbcTemplate db;
    Fare(JdbcTemplate db) { this.db = db; }

    // 요금 계산: CPU를 cpu밀리초 쓰고, DB 연결을 db밀리초 쥐어요
    @GetMapping("/fares/{id}")
    Map<String, Object> fare(@PathVariable int id, @RequestParam(defaultValue = "0") long cpu, @RequestParam(defaultValue = "0") long db) {
        if (db > 0) this.db.queryForObject("SELECT SLEEP(?)", Integer.class, db / 1000.0);
        var clock = ManagementFactory.getThreadMXBean();
        for (long end = clock.getCurrentThreadCpuTime() + cpu * 1_000_000; clock.getCurrentThreadCpuTime() < end; ) Thread.onSpinWait();
        return Map.of("id", id, "by", ME);
    }

    public static void main(String[] args) { SpringApplication.run(Fare.class, args); }
}
