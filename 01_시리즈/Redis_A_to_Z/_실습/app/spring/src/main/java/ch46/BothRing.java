package ch46;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.*;

import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;

import static lab.Lab.*;

/** 서버 두 대에 같은 예약을 두면 몇 번 울리나요? 1초마다 울리게 해서 봐요. */
public class BothRing {
    static final Map<String, Set<String>> rang = new ConcurrentSkipListMap<>();
    // #region ring
    @Configuration @EnableScheduling
    static class Server {
        @Value("${me}") String me;
        @Scheduled(cron = "* * * * * *")           // 1초마다. 서비스에서는 새벽 2시 10분이에요
        void settle() {
            rang.computeIfAbsent(LocalTime.now().withNano(0).toString().substring(6),
                    t -> new ConcurrentSkipListSet<>()).add(me);
        }
    }
    // #endregion
    public static void main(String[] args) {
        try (var a = start("서버 1"); var b = start("서버 2")) { rang.clear(); pause(3200); }
        var full = rang.values().stream().filter(s -> s.size() == 2).count();
        say("같은 초에 울린 서버: %s", rang.values().iterator().hasNext() ? rang.values().stream().skip(1).findFirst().orElseThrow() : "없음");
        say("두 서버가 함께 울린 초가 %s", full >= 2 ? "두 번 넘게 있었어요" : full + "번");
        check(full >= 2, "두 서버가 함께 울려요");
    }
    static org.springframework.context.ConfigurableApplicationContext start(String me) {
        return new SpringApplicationBuilder(Server.class).web(WebApplicationType.NONE).bannerMode(org.springframework.boot.Banner.Mode.OFF)
                .properties("me=" + me, "logging.level.root=OFF", "spring.main.log-startup-info=false").run();
    }
}
