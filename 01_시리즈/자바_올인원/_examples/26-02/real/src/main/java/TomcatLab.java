import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.LogManager;
import javax.tools.ToolProvider;
import org.apache.catalina.Context;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.startup.Tomcat;
import org.apache.coyote.AbstractProtocol;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;

/** 26-02 ⑤~⑨ 진짜 톰캣 11로 MiniContainer의 실험을 다시: mvn -q compile exec:exec */
public class TomcatLab {
    static final AtomicInteger OBJECTS = new AtomicInteger(), INITS = new AtomicInteger(), DESTROYS = new AtomicInteger(), LOGGED = new AtomicInteger();
    static final Set<String> THREADS = new ConcurrentSkipListSet<>();

    // 본문에 나온 서블릿 -------------------------------------------------
    public static class HelloServlet extends HttpServlet {
        private String greeting;                              // 모든 요청이 공유: init에서 한 번만 쓰고 읽기만
        int count;                                            // ✗ 요청마다 count++ 하면 경쟁 상태
        final AtomicInteger safe = new AtomicInteger();

        public HelloServlet() { OBJECTS.incrementAndGet(); }

        @Override public void init() { greeting = getServletConfig().getInitParameter("greeting"); INITS.incrementAndGet(); }

        @Override
        protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
            THREADS.add(Thread.currentThread().getName().replaceAll("http-nio-auto-\\d+-\\d+-", "http-nio-…-"));
            for (int i = 0; i < 1000; i++) { count++; safe.incrementAndGet(); }
            resp.setContentType("text/plain; charset=UTF-8");
            resp.getWriter().print(greeting + " " + req.getParameter("name"));
        }

        @Override public void destroy() { DESTROYS.incrementAndGet(); }
    }

    static class LogFilter extends HttpFilter {
        @Override protected void doFilter(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws IOException, ServletException {
            LOGGED.incrementAndGet();
            if (req.getRequestURI().startsWith("/admin")) { res.sendError(403); return; }      // chain을 안 부르면 여기서 끝
            chain.doFilter(req, res);
        }
    }

    static class SlowServlet extends HttpServlet {
        @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
            THREADS.add(Thread.currentThread().isVirtual() ? "가상 스레드" : "플랫폼 스레드");
            try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            resp.getWriter().print("ok");
        }
    }

    static class WhoServlet extends HttpServlet {
        static final ThreadLocal<String> USER = new ThreadLocal<>();
        @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
            if (req.getHeader("X-User") != null) USER.set(req.getHeader("X-User"));          // ✗ 끝날 때 remove()가 없음
            resp.getWriter().print(USER.get());
        }
    }

    public static void main(String[] args) throws Exception {
        LogManager.getLogManager().reset();                   // 톰캣의 시작 로그를 끄기
        lifecycle();
        busy();
        threadLocal();
        oldApp();
        System.exit(0);
    }

    // ⑤ ------------------------------------------------------------------
    static void lifecycle() throws Exception {
        Tomcat t = tomcat(4, 0, 0, false);
        Context ctx = t.addContext("", null);
        HelloServlet hello = new HelloServlet();
        Tomcat.addServlet(ctx, "hello", hello).addInitParameter("greeting", "안녕");
        ctx.addServletMappingDecoded("/hello", "hello");
        ctx.addServletMappingDecoded("/admin", "hello");
        filter(ctx, new LogFilter());
        t.start();
        List<Integer> codes = fire(t, 400, "/hello?name=kim");
        System.out.println("⑤ 진짜 톰캣 " + org.apache.catalina.util.ServerInfo.getServerNumber() + " — 요청 400개, 요청마다 필드를 1,000번 증가, maxThreads 4");
        System.out.println("  응답 본문 \"" + get(t, "/hello?name=kim").body() + "\", 상태 " + counts(codes) + ", 처리한 스레드 " + THREADS);
        System.out.println("  서블릿 객체 " + OBJECTS + "개, init " + INITS + "번 | count++ 로 센 값 " + hello.count + " vs AtomicInteger " + hello.safe);
        System.out.println("  /admin → " + get(t, "/admin").statusCode() + " (필터에서 멈춤), 필터가 감싼 횟수 " + LOGGED);
        t.stop();
        System.out.println("  톰캣을 내리면 destroy " + DESTROYS + "번");
        t.destroy();
    }

    // ⑥ ⑦ ----------------------------------------------------------------
    static void busy() throws Exception {
        System.out.println("\n⑥ 200ms짜리 요청 12개가 한꺼번에 — 진짜 톰캣은 503 대신 기다리게 해요");
        slow("maxThreads 4                                                 ", 4, 0, 0, 0, false, 12);
        slow("maxThreads 4, maxConnections 4, acceptCount 2                ", 4, 4, 2, 0, false, 12);
        slow("maxThreads 4, maxConnections 4, acceptCount 2, keep-alive 없음", 4, 4, 2, 1, false, 12);
        System.out.println("\n⑦ 200ms짜리 요청 1,000개가 한꺼번에 — 작업 스레드 200개(기본) vs 가상 스레드");
        slow("maxThreads 200, acceptCount 100(기본)", 200, 0, 0, 0, false, 1000);
        slow("가상 스레드,    acceptCount 100(기본)", 200, 0, 0, 0, true, 1000);
        slow("maxThreads 200, acceptCount 1000     ", 200, 0, 1000, 0, false, 1000);
        slow("가상 스레드,    acceptCount 1000     ", 200, 0, 1000, 0, true, 1000);
    }

    static void slow(String name, int threads, int maxConn, int accept, int keepAliveRequests, boolean virtual, int n) throws Exception {
        Tomcat t = tomcat(threads, maxConn, accept, virtual);
        if (keepAliveRequests > 0) t.getConnector().setProperty("maxKeepAliveRequests", "" + keepAliveRequests);
        Context ctx = t.addContext("", null);
        Tomcat.addServlet(ctx, "slow", new SlowServlet());
        ctx.addServletMappingDecoded("/slow", "slow");
        t.start();
        THREADS.clear();
        List<Long> ms = new ArrayList<>();
        TreeMap<String, Integer> result = new TreeMap<>();
        long all = System.nanoTime();
        CountDownLatch go = new CountDownLatch(1);
        try (var ex = Executors.newVirtualThreadPerTaskExecutor(); HttpClient c = client()) {
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < n; i++) fs.add(ex.submit(() -> {
                go.await();
                long s = System.nanoTime();
                String r;
                try { r = "" + c.send(HttpRequest.newBuilder(uri(t, "/slow")).timeout(Duration.ofSeconds(5)).build(), HttpResponse.BodyHandlers.ofString()).statusCode(); }
                catch (IOException e) { r = e.getClass().getSimpleName(); }
                synchronized (ms) { result.merge(r, 1, Integer::sum); if (r.equals("200")) ms.add((System.nanoTime() - s) / 1_000_000); }
                return null;
            }));
            go.countDown();
            for (Future<?> f : fs) f.get();
        }
        ms.sort(null);
        System.out.println("  " + name + " → " + result + ", 응답 시간 " + ms.getFirst() + "~" + ms.getLast() + "ms, 모두 끝나기까지 " + (System.nanoTime() - all) / 1_000_000 + "ms, 처리한 스레드 " + THREADS);
        t.stop();
        t.destroy();
    }

    // ⑧ ------------------------------------------------------------------
    static void threadLocal() throws Exception {
        Tomcat t = tomcat(1, 0, 0, false);
        Context ctx = t.addContext("", null);
        Tomcat.addServlet(ctx, "who", new WhoServlet());
        ctx.addServletMappingDecoded("/who", "who");
        t.start();
        System.out.println("\n⑧ ThreadLocal을 지우지 않는 서블릿 — 작업 스레드 1개");
        try (HttpClient c = client()) {
            StringBuilder sb = new StringBuilder("  ");
            for (String user : new String[] {"kim", null, "lee", null}) {
                var b = HttpRequest.newBuilder(uri(t, "/who"));
                if (user != null) b.header("X-User", user);
                sb.append(user == null ? "(헤더 없음)" : user).append(" → ").append(c.send(b.build(), HttpResponse.BodyHandlers.ofString()).body()).append(" | ");
            }
            System.out.println(sb.substring(0, sb.length() - 3));
        }
        t.stop();
        t.destroy();
    }

    // ⑨ ------------------------------------------------------------------
    static void oldApp() throws Exception {
        System.out.println("\n⑨ javax로 컴파일한 서블릿을 진짜 톰캣 11에 올리면");
        Path web = Files.createDirectories(Path.of("build/oldapp/WEB-INF/classes"));
        String api = System.getProperty("user.home") + "/.m2/repository/javax/servlet/javax.servlet-api/4.0.1/javax.servlet-api-4.0.1.jar";
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-cp", api, "-d", web.toString(), "old/OldServlet.java");
        if (rc != 0) throw new IllegalStateException("컴파일 실패 — 먼저 mvn dependency:get -Dartifact=javax.servlet:javax.servlet-api:4.0.1");
        Files.writeString(web.resolveSibling("web.xml"), """
                <web-app xmlns="https://jakarta.ee/xml/ns/jakartaee" version="6.1">
                  <servlet><servlet-name>old</servlet-name><servlet-class>OldServlet</servlet-class></servlet>
                  <servlet-mapping><servlet-name>old</servlet-name><url-pattern>/old</url-pattern></servlet-mapping>
                </web-app>""");
        call("그대로 올림       ", web.getParent().getParent());
        Path converted = Path.of("build/newapp");
        var m = new org.apache.tomcat.jakartaee.Migration();
        m.setSource(web.getParent().getParent().toFile());
        m.setDestination(converted.toFile());
        m.execute();
        call("마이그레이션 도구로 변환", converted);
    }

    static void call(String name, Path app) throws Exception {
        Tomcat t = tomcat(4, 0, 0, false);
        Context ctx = t.addWebapp(t.getHost(), "", app.toFile().getAbsolutePath(), (org.apache.catalina.LifecycleListener) new org.apache.catalina.startup.ContextConfig());
        ctx.setParentClassLoader(TomcatLab.class.getClassLoader());
        t.start();
        HttpResponse<String> r = get(t, "/old");
        String cause = r.body().replace("&#47;", "/").replaceAll("(?s).*?(java\\.lang\\.[A-Za-z]*(?:Error|Exception): [^\\s<]+).*", "$1");
        System.out.println("  " + name + " → " + r.statusCode() + " " + (r.statusCode() == 200 ? r.body() : cause));
        t.stop();
        t.destroy();
    }

    // 도우미 --------------------------------------------------------------
    static Tomcat tomcat(int threads, int maxConn, int accept, boolean virtual) throws IOException {
        Tomcat t = new Tomcat();
        t.setBaseDir(new File("build/tomcat").getAbsolutePath());
        Connector c = new Connector();
        c.setPort(0);
        AbstractProtocol<?> p = (AbstractProtocol<?>) c.getProtocolHandler();
        p.setMaxThreads(threads);
        p.setMinSpareThreads(Math.min(threads, 4));
        if (maxConn > 0) p.setMaxConnections(maxConn);
        if (accept > 0) p.setAcceptCount(accept);
        if (virtual) c.setProperty("useVirtualThreads", "true");
        t.setConnector(c);
        return t;
    }

    static void filter(Context ctx, HttpFilter f) {
        FilterDef d = new FilterDef();
        d.setFilterName("log");
        d.setFilter(f);
        ctx.addFilterDef(d);
        FilterMap m = new FilterMap();
        m.setFilterName("log");
        m.addURLPatternDecoded("/*");
        m.setDispatcher(DispatcherType.REQUEST.name());
        ctx.addFilterMap(m);
    }

    static HttpClient client() { return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(2)).build(); }

    static URI uri(Tomcat t, String path) { return URI.create("http://localhost:" + t.getConnector().getLocalPort() + path); }

    static HttpResponse<String> get(Tomcat t, String path) throws Exception {
        try (HttpClient c = client()) { return c.send(HttpRequest.newBuilder(uri(t, path)).build(), HttpResponse.BodyHandlers.ofString()); }
    }

    static List<Integer> fire(Tomcat t, int n, String path) throws Exception {
        List<Integer> codes = new ArrayList<>();
        try (var ex = Executors.newFixedThreadPool(16); HttpClient c = client()) {
            List<Future<Integer>> fs = new ArrayList<>();
            for (int i = 0; i < n; i++) fs.add(ex.submit(() -> c.send(HttpRequest.newBuilder(uri(t, path)).build(), HttpResponse.BodyHandlers.ofString()).statusCode()));
            for (Future<Integer> f : fs) codes.add(f.get());
        }
        return codes;
    }

    static TreeMap<Integer, Integer> counts(List<Integer> codes) {
        TreeMap<Integer, Integer> m = new TreeMap<>();
        for (int c : codes) m.merge(c, 1, Integer::sum);
        return m;
    }
}
