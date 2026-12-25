package ch56;

import static kit.Kit.*;

import java.lang.reflect.*;
import java.sql.Connection;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.RideApp;
import ride.delivery.Relay;
import ride.rental.ReturnBike;

/** 반납 한 번과 전달 한 번을 진짜로 돌리면서, 어느 모듈이 어느 DB에 무엇을 했는지 차례로 적어요. */
public class DrawRun {
    static final List<String> SEEN = new ArrayList<>();

    //#region where
    /** 지금 도는 코드가 지나온 모듈. 스택에서 ride.모듈 이름만 골라요. */
    static String path() {
        var modules = StackWalker.getInstance().walk(s -> s
                .map(StackWalker.StackFrame::getClassName)
                .filter(c -> c.matches("ride\\.\\w+\\..*"))
                .map(c -> c.split("\\.")[1]).toList());
        var way = new ArrayDeque<String>();
        for (var m : modules)
            if (!m.equals(way.peekFirst())) way.addFirst(m);
        return String.join(" → ", way);
    }
    //#endregion
    static void saw(String db, String what) { SEEN.add(pad(path(), 21) + pad(db, 9) + what); }

    static Object watch(Object real, String db) {
        return Proxy.newProxyInstance(DrawRun.class.getClassLoader(), new Class<?>[]{real instanceof DataSource ? DataSource.class : Connection.class}, (p, m, a) -> {
            if (m.getName().equals("prepareStatement")) saw(db, brief((String) a[0]));
            if (m.getName().equals("commit")) saw(db, "커밋");
            try { var out = m.invoke(real, a); return out instanceof Connection c ? watch(c, db) : out; } catch (InvocationTargetException e) { throw e.getCause(); }
        });
    }
    static String brief(String sql) {
        var w = sql.strip().replaceAll("\\s+", " ").replace("(", " (").split(" ");
        return switch (w[0].toUpperCase()) {
            case "SELECT" -> { int at = 0; while (!w[at].equalsIgnoreCase("FROM")) at++; yield "SELECT " + w[at + 1]; }
            case "UPDATE" -> "UPDATE " + w[1];
            default -> w[0].toUpperCase() + " " + w[2];
        };
    }
    public static void main(String[] args) {
        var on = new boolean[1];
        try (var app = new SpringApplicationBuilder(RideApp.class).web(WebApplicationType.NONE).properties("spring.boot.enableautoconfiguration=false", "spring.main.banner-mode=off")
                .initializers(c -> ((GenericApplicationContext) c).registerBean("watcher", BeanPostProcessor.class, () -> new BeanPostProcessor() {
                    @Override public Object postProcessAfterInitialization(Object b, String name) { return b instanceof DataSource ? watch(b, name.equals("rentalDb") ? "대여 DB" : "보상 DB") : b; }
                })).run()) {
            new JdbcTemplate(app.getBean("rentalDb", DataSource.class)).update("INSERT INTO rental(tenant,rental_id,rider,bike) VALUES('A','R1','U1','B17')");
            SEEN.clear();
            app.getBean(ReturnBike.class).close("A", "R1", "E1", kit.Ride.BEFORE);
            SEEN.add("(여기서 이용자에게 \"반납됐어요\"라고 답할 수 있어요)");
            app.getBean(Relay.class).deliver("A", "E1");
        }
        say("    %s%s%s", pad("지나온 모듈", 21), pad("어디에", 9), "한 일");
        int n = 0; for (var s : SEEN) say("%s", s.startsWith("(") ? "    " + s : "%2d. %s".formatted(++n, s));
    }
}
