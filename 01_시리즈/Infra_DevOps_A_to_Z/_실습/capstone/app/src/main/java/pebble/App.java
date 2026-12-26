package pebble;

import java.time.Duration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.*;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 돌멩이 서비스. 자전거를 빌려주는 가상의 서비스예요. JAR는 하나이고 APP_ROLE로 하는 일이 갈려요. */
@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(App.Settings.class)
public class App {
    public static void main(String[] args) throws Exception {
        var role = System.getenv().getOrDefault("APP_ROLE", "api");
        if (role.equals("migrate")) { Migrate.run(); return; }                    // 표를 바꾸고 끝나요
        var app = new SpringApplication(App.class);
        if (role.equals("device") || role.equals("ai")) app.setAdditionalProfiles("nodb");
        app.run(args);
    }

    /** 이름이나 형식이 틀리면 켜지지 않게 한곳에 모아요 (10장). */
    @ConfigurationProperties("app")
    public record Settings(String role, String release, boolean mapEnabled, boolean faults, String deviceUrl, Duration deviceTimeout,
                           Duration deviceDelay, String aiUrl, Duration aiTimeout, int aiSlots, Duration aiCost, Duration poll, Duration receiptTime) { }
}
