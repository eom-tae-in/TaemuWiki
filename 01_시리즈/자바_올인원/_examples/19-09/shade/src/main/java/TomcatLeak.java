import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import javax.tools.ToolProvider;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;

/** 19-09: 웹앱이 자기 WEB-INF/lib의 드라이버를 등록해 둔 채 내려가면 톰캣이 뭐라고 하는지 봐요 */
public class TomcatLeak {
    public static void main(String[] args) throws Exception {
        Path base = Files.createTempDirectory("tomcat"), app = base.resolve("webapps/shop"), lib = app.resolve("WEB-INF/lib"), classes = app.resolve("WEB-INF/classes");
        Files.createDirectories(lib);
        Files.createDirectories(classes);
        Path pg = Path.of(args[0]);
        Files.copy(pg, lib.resolve("postgresql.jar"));
        Path src = base.resolve("Boot.java");
        Files.writeString(src, """
                import jakarta.servlet.*;
                public class Boot implements ServletContextListener {
                    @Override public void contextInitialized(ServletContextEvent e) {
                        try { Class.forName("org.postgresql.Driver"); } catch (ClassNotFoundException x) { throw new IllegalStateException(x); }
                        System.out.println("웹앱 시작: 드라이버를 올린 로더 " + Thread.currentThread().getContextClassLoader().getClass().getSimpleName());
                    }
                }
                """);
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(), "-cp", System.getProperty("java.class.path"), src.toString());
        if (rc != 0) throw new IllegalStateException("javac " + rc);

        Tomcat t = new Tomcat();
        t.setBaseDir(base.toString());
        t.setPort(0);
        t.getConnector();
        Context c = t.addContext("/shop", app.toString());
        c.setParentClassLoader(TomcatLeak.class.getClassLoader());
        c.addLifecycleListener(new Tomcat.FixContextListener());
        var loader = new org.apache.catalina.loader.WebappLoader();
        c.setLoader(loader);
        c.setResources(new org.apache.catalina.webresources.StandardRoot(c));
        c.addApplicationListener("Boot");
        t.start();
        System.out.println("상태: " + c.getState());
        c.stop();     // 재배포할 때 톰캣이 하는 일: 웹앱 멈추기
        System.out.println("멈춘 뒤 DriverManager에 남은 드라이버: " + DriverManager.drivers().map(d -> d.getClass().getName()).toList());
        t.stop();
        t.destroy();
    }
}
