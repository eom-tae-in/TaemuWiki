package ride;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;

/** V3의 대여 앱. V2의 모듈을 그대로 쓰고, 보상으로 가는 길과 "내 포인트"를 읽는 곳만 바꿔 끼워요. */
@SpringBootApplication
@EnableScheduling
@ComponentScan(excludeFilters = {@ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class), @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = RideApp.class)})
public class SplitApp {
    public static void main(String[] args) {
        var app = SpringApplication.run(SplitApp.class, args);
        System.out.println("PORT " + app.getEnvironment().getProperty("local.server.port"));
    }
}
