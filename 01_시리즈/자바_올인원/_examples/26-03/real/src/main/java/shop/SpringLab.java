package shop;

import extra.Extras;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.jdbc.core.JdbcTemplate;

/** 26-03 ⑥~⑩ 진짜 스프링 부트로 미니 컨테이너의 실험을 다시: mvn -q compile exec:exec */
public class SpringLab {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { child(args[0]); return; }
        proxies();
        scan();
        autoConfig();
        cycles();
        configurationProxy();
        System.exit(0);
    }

    static ConfigurableApplicationContext start(List<Class<?>> extra, String... props) {
        List<Class<?>> sources = new ArrayList<>(List.of(ShopApp.class));
        sources.addAll(extra);
        return new SpringApplicationBuilder(sources.toArray(Class[]::new)).properties(props).run();
    }

    // ⑥ ------------------------------------------------------------------
    static void proxies() {
        System.out.println("⑥ 프록시와 트랜잭션 — 스프링 부트 " + org.springframework.boot.SpringBootVersion.getVersion() + ", 스프링 프레임워크 " + org.springframework.core.SpringVersion.getVersion());
        for (String cglib : new String[] {"true", "false"}) {
            try (var ctx = start(List.of(), "spring.aop.proxy-target-class=" + cglib)) {
                OrderService orders = ctx.getBean(OrderService.class);
                System.out.println("  proxy-target-class=" + cglib + (cglib.equals("true") ? "(기본)" : "") + " → " + orders.getClass().getName() + ", 상위 클래스 " + orders.getClass().getSuperclass().getSimpleName());
                try { ctx.getBean(DefaultOrderService.class); System.out.println("      getBean(DefaultOrderService.class) → 성공"); }
                catch (NoSuchBeanDefinitionException e) { System.out.println("      getBean(DefaultOrderService.class) → " + e.getClass().getSimpleName()); }
                if (cglib.equals("false")) continue;
                TxLog tx = ctx.getBean(TxLog.class);
                JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);
                call("place(kim, 2)       ", tx, jdbc, () -> orders.place("kim", 2));
                call("place(lee, 0)       ", tx, jdbc, () -> orders.place("lee", 0));
                call("importAll(\" \")      ", tx, jdbc, () -> { orders.importAll(" "); return null; });
                call("importStrict(\" \")   ", tx, jdbc, () -> { orders.importStrict(" "); return null; });
                call("밖에서 audit(\"x\")   ", tx, jdbc, () -> { orders.audit("x"); return null; });
                System.out.println("      주입된 Notifier → " + ((DefaultOrderService) org.springframework.aop.framework.AopProxyUtils.getSingletonTarget(orders)).notifier.getClass().getSimpleName());
            }
        }
    }

    interface Work { Object run() throws Exception; }

    static void call(String name, TxLog tx, JdbcTemplate jdbc, Work w) {
        tx.log.clear();
        int before = jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class);
        String r;
        try { r = "" + w.run(); } catch (Exception e) { r = e.getClass().getSimpleName(); }
        System.out.println("      " + name + " → " + r + " | " + tx.log + " | 늘어난 주문 " + (jdbc.queryForObject("SELECT count(*) FROM orders", Integer.class) - before) + "행");
    }

    // ⑦ ------------------------------------------------------------------
    static void scan() throws Exception {
        System.out.println("\n⑦ 컴포넌트 스캔 — 무엇으로 읽고, 무엇을 로딩하나");
        System.out.println("  이 JDK에서 스프링이 고른 읽기 도구 → " + MetadataReaderFactory.create((org.springframework.core.io.ResourceLoader) null).getClass().getSimpleName());
        List<String> log = java(System.getProperty("java.class.path"), "start", "-Xlog:class+load:stdout");
        long shop = log.stream().filter(l -> l.contains("] shop.") && l.contains("source: file")).count();
        System.out.println("  로딩된 클래스 " + log.stream().filter(l -> l.contains("source:")).count() + "개, 그중 shop 패키지 " + shop + "개 | Unused 로딩? " + log.stream().anyMatch(l -> l.contains("] shop.Unused ")));
    }

    // ⑧ ------------------------------------------------------------------
    static void autoConfig() throws Exception {
        System.out.println("\n⑧ 자동 설정 — 클래스 경로와 내 빈에 따라 물러나기");
        try (var ctx = start(List.of())) { report("H2가 있음          ", ctx); }
        try (var ctx = start(List.of(Extras.MyDataSource.class))) { report("내 DataSource 빈 추가", ctx); }
        String noH2 = Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).filter(p -> !p.contains("h2")).collect(Collectors.joining(File.pathSeparator));
        java(noH2, "start").stream().filter(l -> l.startsWith("실패")).forEach(l -> System.out.println("  H2 jar를 빼면       → " + l));
    }

    static void report(String name, ConfigurableApplicationContext ctx) {
        DataSource ds = ctx.getBean(DataSource.class);
        var report = ConditionEvaluationReport.get(ctx.getBeanFactory());
        long on = report.getConditionAndOutcomesBySource().values().stream().filter(ConditionEvaluationReport.ConditionAndOutcomes::isFullMatch).count();
        System.out.println("  " + name + " → DataSource 빈 " + Arrays.toString(ctx.getBeanNamesForType(DataSource.class)) + " " + ds.getClass().getSimpleName() + " | 조건을 통과한 항목 " + on + "개 / 살펴본 항목 " + report.getConditionAndOutcomesBySource().size() + "개");
        report.getConditionAndOutcomesBySource().forEach((k, v) -> {
            if (k.endsWith("DataSourceAutoConfiguration$EmbeddedDatabaseConfiguration") || k.endsWith("DataSourceAutoConfiguration$PooledDataSourceConfiguration"))
                v.forEach(o -> { if (!o.getOutcome().isMatch()) System.out.println("      " + k.replaceAll(".*\\$", "") + " 물러남: " + o.getOutcome().getMessage()); });
        });
    }

    // ⑨ ------------------------------------------------------------------
    static void cycles() {
        System.out.println("\n⑨ 시작 실패 — 스프링이 말해 주는 것");
        fail("생성자 순환               ", List.of(Extras.Alpha.class, Extras.Beta.class, Extras.Gamma.class));
        fail("필드 순환(부트 기본)      ", List.of(Extras.FieldCycleA.class, Extras.FieldCycleB.class));
        fail("필드 순환 + allow-circular-references=true", List.of(Extras.FieldCycleA.class, Extras.FieldCycleB.class), "spring.main.allow-circular-references=true");
        fail("생성자에서 @Autowired 필드 쓰기", List.of(Extras.EarlyUser.class));
    }

    static void fail(String name, List<Class<?>> extra, String... props) {
        try (var ctx = start(extra, props)) { System.out.println("  " + name + " → 시작 성공"); }
        catch (Exception e) { System.out.println("  " + name + " → " + why(e)); }
    }

    static String why(Throwable e) {
        Throwable root = NestedExceptionUtils.getMostSpecificCause(e);
        String path = "";
        for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof BeanCreationException b && b.getBeanName() != null) path += (path.isEmpty() ? "" : " → ") + b.getBeanName().replace("extra.Extras$", "");
        return root.getClass().getSimpleName() + ": " + String.valueOf(root.getMessage()).lines().findFirst().orElse("").replace("extra.Extras$", "") + (path.isEmpty() ? "" : " (만들던 순서 " + path + ")");
    }

    // ⑩ ------------------------------------------------------------------
    static void configurationProxy() {
        System.out.println("\n⑩ @Configuration의 @Bean 메서드를 자바 코드에서 두 번 더 부르면");
        try (var ctx = start(List.of(Extras.Full.class))) { System.out.println("  proxyBeanMethods=true(기본) → 설정 클래스 " + ctx.getBean(Extras.Full.class).getClass().getSimpleName() + ", part()가 실제로 만든 횟수 " + Extras.Full.made()); }
        try (var ctx = start(List.of(Extras.Lite.class))) { System.out.println("  proxyBeanMethods=false      → 설정 클래스 " + ctx.getBean(Extras.Lite.class).getClass().getSimpleName() + ", part()가 실제로 만든 횟수 " + Extras.Lite.made()); }
    }

    // 자식 JVM ------------------------------------------------------------
    static void child(String what) {
        try (var ctx = start(List.of())) { System.out.println("시작 성공, 빈 " + ctx.getBeanDefinitionCount() + "개"); }
        catch (Exception e) { System.out.println("실패 " + why(e)); }
    }

    static List<String> java(String cp, String arg, String... opts) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of(System.getProperty("java.home") + "/bin/java", "-Dstdout.encoding=UTF-8"));
        cmd.addAll(List.of(opts));
        cmd.addAll(List.of("-cp", cp, "shop.SpringLab", arg));
        Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().toList();
        p.waitFor();
        return out;
    }
}
