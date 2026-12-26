package moduta;

import java.nio.file.*;
import org.flywaydb.core.Flyway;

/** 표를 바꾸는 일은 앱이 켜질 때 하지 않고 따로 한 번 해요. 끝나면 종료 코드 0이에요. */
final class Migrate {
    static void run() throws java.io.IOException {
        var env = System.getenv();
        var secret = Path.of("/run/secrets/db-password");
        var password = Files.exists(secret) ? Files.readString(secret).strip() : env.get("DB_PASSWORD");
        var result = Flyway.configure()
                .dataSource(env.get("DB_URL"), env.get("DB_USER"), password)
                .locations(env.getOrDefault("FLYWAY_LOCATIONS", "classpath:db/migration").split(","))
                .connectRetries(Integer.parseInt(env.getOrDefault("DB_RETRIES", "0")))
                .load().migrate();
        System.out.printf("이번에 적용한 것 %d개, 지금 버전 %s%n", result.migrationsExecuted, result.targetSchemaVersion == null ? "그대로" : result.targetSchemaVersion);
    }
}
