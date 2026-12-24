package boot;

import lab.*;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.ArrayList;
import java.util.List;

/** 스프링 부트를 실습용 Redis와 MySQL에 붙여 켜요. */
public final class Boot {
    public static ConfigurableApplicationContext start(int redisPort, Db db, Class<?> app, String... props) { return start(WebApplicationType.NONE, redisPort, db, app, props); }
    /** 웹 서버까지 켜요. 비어 있는 포트를 골라요. */
    public static ConfigurableApplicationContext web(int redisPort, Db db, Class<?> app, String... props) {
        var all = new ArrayList<>(List.of("server.port=0", "server.address=127.0.0.1")); all.addAll(List.of(props));
        return start(WebApplicationType.SERVLET, redisPort, db, app, all.toArray(String[]::new));
    }
    private static ConfigurableApplicationContext start(WebApplicationType type, int redisPort, Db db, Class<?> app, String... props) {
        var p = new ArrayList<>(List.of("spring.data.redis.host=127.0.0.1", "spring.data.redis.port=" + redisPort,
                "logging.level.root=OFF", "spring.main.log-startup-info=false"));
        if (db == null) p.add("spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration");
        else p.addAll(List.of("spring.datasource.url=" + db.url, "spring.datasource.username=root", "spring.datasource.password=lab", "spring.datasource.hikari.maximum-pool-size=10"));
        p.addAll(List.of(props));
        return new SpringApplicationBuilder(app).web(type)
                .bannerMode(org.springframework.boot.Banner.Mode.OFF).properties(p.toArray(String[]::new)).run();
    }
}
