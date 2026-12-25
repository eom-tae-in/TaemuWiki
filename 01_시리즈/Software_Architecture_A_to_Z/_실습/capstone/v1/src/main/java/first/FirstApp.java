package first;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** V1. 앱 하나, DB 하나, 트랜잭션 하나. */
@SpringBootApplication
@EnableScheduling
public class FirstApp {
    public static void main(String[] args) {
        var app = SpringApplication.run(FirstApp.class, args);
        System.out.println("PORT " + app.getEnvironment().getProperty("local.server.port"));
    }
}
