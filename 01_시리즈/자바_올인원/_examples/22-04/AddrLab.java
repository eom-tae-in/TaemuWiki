import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;

/**
 * 22-04 URL·URI·InetAddress — 실습
 *   ① URI 해부   ② 상대 경로 풀기와 정규화   ③ 인코딩: URLEncoder(폼)와 URI(경로)는 달라요   ④ 숫자 주소 읽기
 *   ⑤~⑧ 가짜 DNS(이름 해석기 SPI, resolver/)를 끼운 자식 JVM: 캐시 / TTL 만료와 stale / 실패 캐시 / URL.equals의 DNS 질의
 * 실행: java -Dstdout.encoding=UTF-8 AddrLab.java   (⑤~⑧은 resolver/를 컴파일해 work/에 두고 자식 JVM으로 돌린 뒤 지워요)
 */
public class AddrLab {
    public static void main(String[] args) throws Exception {
        anatomy();
        resolve();
        encoding();
        literals();
        dnsChildren();
    }

    // ① ------------------------------------------------------------------
    static void anatomy() throws Exception {
        System.out.println("① URI 해부");
        URI u = new URI("https", "kim", "shop.example.com", 8443, "/api/v1/자바 책", "q=자바&page=2", "top");
        System.out.println("  여러 인자 생성자 → " + u);
        System.out.println("  toASCIIString() → " + u.toASCIIString());
        System.out.printf("  scheme=%s userInfo=%s host=%s port=%d%n  path=%s rawPath=%s%n  query=%s rawQuery=%s fragment=%s%n",
                u.getScheme(), u.getUserInfo(), u.getHost(), u.getPort(), u.getPath(), u.getRawPath(), u.getQuery(), u.getRawQuery(), u.getFragment());
        try { new URI("https://shop.example.com/자바 책"); }
        catch (URISyntaxException e) { System.out.println("  문자열 하나로 공백이 든 URI → URISyntaxException: " + e.getMessage()); }
        URI noPort = URI.create("https://shop.example.com/a");
        System.out.println("  포트를 안 쓰면 getPort() = " + noPort.getPort() + ", toURL().getDefaultPort() = " + noPort.toURL().getDefaultPort());
        System.out.println("  mailto:kim@shop.example.com → opaque=" + URI.create("mailto:kim@shop.example.com").isOpaque() + ", host=" + URI.create("mailto:kim@shop.example.com").getHost());
    }

    // ② ------------------------------------------------------------------
    static void resolve() {
        System.out.println("\n② 상대 경로 풀기와 정규화");
        URI base = URI.create("https://shop.example.com/docs/guide/index.html?v=1");
        for (String rel : List.of("intro.html", "../img/logo.png", "/api/items", "?v=2", "#top", "//cdn.example.com/x.js", "https://other.com/"))
            System.out.printf("  %-26s → %s%n", rel, base.resolve(rel));
        System.out.println("  /a/b/../c/./d.html normalize → " + URI.create("/a/b/../c/./d.html").normalize());
        URI docs = URI.create("https://shop.example.com/docs/");
        System.out.println("  relativize(docs/, docs/guide/index.html) → " + docs.relativize(URI.create("https://shop.example.com/docs/guide/index.html")));
        System.out.println("  대소문자: equals(HTTPS://Shop.Example.com/A, https://shop.example.com/A) = "
                + URI.create("HTTPS://Shop.Example.com/A").equals(URI.create("https://shop.example.com/A"))
                + ", 경로 /A vs /a = " + URI.create("https://shop.example.com/A").equals(URI.create("https://shop.example.com/a")));
    }

    // ③ ------------------------------------------------------------------
    static void encoding() throws Exception {
        System.out.println("\n③ 인코딩 — 폼(쿼리 값)과 경로는 규칙이 달라요");
        String v = "자바 책&a=b+c";
        String form = URLEncoder.encode(v, StandardCharsets.UTF_8);
        String path = new URI(null, null, "/search/" + v, null).getRawPath();
        System.out.println("  원래 값: " + v);
        System.out.println("  URLEncoder.encode (application/x-www-form-urlencoded) → " + form);
        System.out.println("  URI 경로 인코딩                                     → " + path);
        System.out.println("  URLDecoder.decode(\"a+b%2Bc\") → " + URLDecoder.decode("a+b%2Bc", StandardCharsets.UTF_8) + "   URI 경로의 a+b%2Bc → " + URI.create("/a+b%2Bc").getPath());
        String wrong = "https://shop.example.com/search/" + URLEncoder.encode("자바 책", StandardCharsets.UTF_8);
        System.out.println("  경로에 URLEncoder를 쓰면: " + wrong + " → 서버가 읽은 경로 " + URI.create(wrong).getPath());
        System.out.println("  쿼리를 이어 붙이기: ?q=" + URLEncoder.encode("a&b=c", StandardCharsets.UTF_8) + "  (인코딩 안 하면 ?q=a&b=c — 값이 둘로 쪼개짐)");
    }

    // ④ ------------------------------------------------------------------
    static void literals() throws Exception {
        System.out.println("\n④ 숫자 주소 읽기");
        for (String s : List.of("10.0.0.5", "127.1", "2130706433", "0x7f.1", "010.0.0.1", "::1", "[::1]"))
            System.out.printf("  getByName(%-12s) → %s%n", "\"" + s + "\"", tryGet(s));
        for (String s : List.of("10.0.0.5", "127.1", "010.0.0.1"))
            System.out.printf("  Inet4Address.ofLiteral(%-12s) → %s%n", "\"" + s + "\"", tryOf(s));
        System.out.println("  10.0.0.5의 isSiteLocal=" + InetAddress.getByName("10.0.0.5").isSiteLocalAddress() + ", 169.254.1.1 isLinkLocal=" + InetAddress.getByName("169.254.1.1").isLinkLocalAddress()
                + ", 0.0.0.0 isAnyLocal=" + InetAddress.getByName("0.0.0.0").isAnyLocalAddress());
        InetSocketAddress un = InetSocketAddress.createUnresolved("shop.example.com", 443);
        System.out.println("  createUnresolved → " + un + " isUnresolved=" + un.isUnresolved() + "  (DNS를 프록시 쪽에 맡길 때)");
    }

    static String tryGet(String s) {
        try { InetAddress a = InetAddress.getByName(s); return a.getHostAddress() + (a.isLoopbackAddress() ? " (루프백)" : ""); }
        catch (UnknownHostException e) { return "UnknownHostException"; }
    }

    static String tryOf(String s) {
        try { return Inet4Address.ofLiteral(s).getHostAddress(); }
        catch (IllegalArgumentException e) { return "IllegalArgumentException"; }
    }

    // ⑤~⑧ ----------------------------------------------------------------
    static void dnsChildren() throws Exception {
        Path here = Path.of("").toAbsolutePath(), work = here.resolve("work"), classes = work.resolve("classes");
        Files.createDirectories(classes.resolve("META-INF/services"));
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", classes.toString(),
                here.resolve("resolver/lab/FakeDns.java").toString(), here.resolve("resolver/lab/DnsChild.java").toString());
        if (rc != 0) throw new IllegalStateException("컴파일 실패");
        Files.copy(here.resolve("resolver/META-INF/services/java.net.spi.InetAddressResolverProvider"),
                classes.resolve("META-INF/services/java.net.spi.InetAddressResolverProvider"), StandardCopyOption.REPLACE_EXISTING);
        try {
            System.out.println("\n⑤ DNS 캐시 — 바뀐 주소를 못 봐요");
            child(classes, "cache");
            System.out.println("\n⑥ TTL 1초로 줄이면, 그리고 DNS가 죽으면");
            child(classes, "expire", "1");
            child(classes, "expire", "1", "60");
            System.out.println("\n⑦ '없다'는 답도 캐시돼요");
            child(classes, "negative");
            System.out.println("\n⑧ URL.equals는 DNS에 물어요");
            child(classes, "url");
        } finally {
            try (var s = Files.walk(work)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
    }

    static void child(Path classes, String... args) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of(ProcessHandle.current().info().command().orElse("java"), "-Dstdout.encoding=UTF-8", "-cp", classes.toString(), "lab.DnsChild"));
        cmd.addAll(List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        System.out.print(new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        p.waitFor();
    }
}
