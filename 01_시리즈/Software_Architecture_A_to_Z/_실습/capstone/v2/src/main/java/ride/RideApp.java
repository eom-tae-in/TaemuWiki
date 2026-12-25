package ride;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** V2. 앱 하나 안에 모듈 여럿. 대여와 보상은 DB도 커밋도 따로예요. */
@SpringBootApplication
@EnableScheduling
public class RideApp {
    public static void main(String[] args) {
        var app = SpringApplication.run(RideApp.class, args);
        System.out.println("PORT " + app.getEnvironment().getProperty("local.server.port"));
    }
}
