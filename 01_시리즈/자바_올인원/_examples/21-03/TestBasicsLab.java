import org.junit.*;
import org.junit.runner.*;
import org.junit.runner.manipulation.Sorter;
import org.junit.runner.notification.Failure;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;

import static org.junit.Assert.*;

/**
 * 21-03 테스트의 기초 — JUnit 4.13.2로 직접 돌려 보기
 *   ① 첫 단위 테스트와 실패 메시지   ② 순서에 기대는 테스트   ③ 시간에 기대는 테스트와 Clock 주입   ④ 피라미드의 층별 비용
 *   java -cp "junit-4.13.2.jar:hamcrest-core-1.3.jar" -Dstdout.encoding=UTF-8 TestBasicsLab.java
 */
public class TestBasicsLab {

    // ── 테스트 대상 ────────────────────────────────────────
    public static class PriceCalculator {
        private final Clock clock;
        public PriceCalculator(Clock clock) { this.clock = clock; }
        /** 회원은 10% 할인, 주말엔 추가 20%, 1원 단위 버림 */
        public long finalPrice(long price, boolean member) {
            double rate = member ? 0.10 : 0.0;
            DayOfWeek d = LocalDate.now(clock).getDayOfWeek();
            if (d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY) rate += 0.20;
            return (long) (price * (1 - rate));
        }
    }

    // ── ① 첫 단위 테스트 ───────────────────────────────────
    public static class PriceTest {
        static final Clock WED = Clock.fixed(Instant.parse("2026-10-28T03:00:00Z"), ZoneId.of("Asia/Seoul"));   // 수요일
        @Test public void 비회원은_정가() {
            assertEquals(10_000, new PriceCalculator(WED).finalPrice(10_000, false));                  // Arrange·Act·Assert 한 줄씩
        }
        @Test public void 회원은_10퍼센트_할인() {
            assertEquals(9_000, new PriceCalculator(WED).finalPrice(10_000, true));
        }
        @Test public void 회원_가격_999원() {
            assertEquals("999원의 10% 할인은 899원(1원 단위 버림)", 899, new PriceCalculator(WED).finalPrice(999, true));
        }
        @Test public void 일부러_틀린_기대값() {
            assertEquals(9_100, new PriceCalculator(WED).finalPrice(10_000, true));
        }
    }

    public static class AssertKeywordTest {                                  // 자바의 assert 문으로 쓴 테스트
        @Test public void 일더하기일은_삼() { assert 1 + 1 == 3 : "1 + 1은 3이 아님"; }
    }

    // ── ② 순서에 기대는 테스트 ─────────────────────────────
    public static class CartTest {
        static final List<String> CART = new ArrayList<>();                 // 테스트끼리 공유하는 static 상태
        @Test public void a_담기() { CART.add("책"); assertEquals(1, CART.size()); }
        @Test public void b_결제() { assertFalse("장바구니가 비어 있으면 결제 불가", CART.isEmpty()); CART.clear(); }
    }
    public static class CartTestFixed {
        final List<String> cart = new ArrayList<>();                         // 테스트마다 새 인스턴스 → 새 상태
        @Before public void 준비() { cart.add("책"); }
        @Test public void a_담기() { assertEquals(1, cart.size()); }
        @Test public void b_결제() { assertFalse(cart.isEmpty()); cart.clear(); }
    }

    // ── ③ 시간에 기대는 테스트 ─────────────────────────────
    public static class WeekendTestNow {
        @Test public void 회원은_9000원() { assertEquals(9_000, new PriceCalculator(Clock.systemDefaultZone()).finalPrice(10_000, true)); }
    }

    public static class WeekendTest {
        static final Clock SAT = Clock.fixed(Instant.parse("2026-10-31T03:00:00Z"), ZoneId.of("Asia/Seoul"));   // 토요일
        @Test public void 주말_비회원_1000원은_800원() { assertEquals(800, new PriceCalculator(SAT).finalPrice(1_000, false)); }
        @Test public void 주말_회원_10000원은_7000원() { assertEquals(7_000, new PriceCalculator(SAT).finalPrice(10_000, true)); }
        @Test public void 주말_회원_700원은_490원() { assertEquals(490, new PriceCalculator(SAT).finalPrice(700, true)); }
    }

    static String run(Class<?> c, Comparator<Description> order) {
        Request r = Request.aClass(c);
        if (order != null) r = r.sortWith(order);
        Result res = new JUnitCore().run(r);
        StringBuilder sb = new StringBuilder(String.format("실행 %d, 실패 %d, %d ms", res.getRunCount(), res.getFailureCount(), res.getRunTime()));
        for (Failure f : res.getFailures()) sb.append("\n       ✗ ").append(f.getDescription().getMethodName()).append(": ").append(f.getMessage());
        return sb.toString();
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("assert")) { System.out.print(run(AssertKeywordTest.class, null).replace("\n", " ")); return; }
        Comparator<Description> byName = Comparator.comparing(Description::getMethodName);
        System.out.println("① 첫 단위 테스트 (JUnit 4.13.2)");
        System.out.println("   " + run(PriceTest.class, byName));
        for (String ea : List.of("", "-ea")) {                                   // 단언 켜기는 JVM 옵션이라 새 JVM으로
            List<String> cmd = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString()));
            if (!ea.isEmpty()) cmd.add(ea);
            cmd.addAll(List.of("-Dstdout.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "TestBasicsLab.java", "assert"));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.startsWith("Picked up")).reduce("", (x, y) -> x + y);
            p.waitFor();
            System.out.printf("   assert 문으로 쓴 테스트 (%-8s): %s%n", ea.isEmpty() ? "-ea 없음" : "-ea", out);
        }

        System.out.println("\n② 순서에 기대는 테스트 — static 장바구니를 두 테스트가 공유");
        System.out.println("   이름 순(a → b):  " + run(CartTest.class, byName));
        CartTest.CART.clear();
        System.out.println("   거꾸로(b → a):   " + run(CartTest.class, byName.reversed()));
        System.out.println("   고친 판, 거꾸로: " + run(CartTestFixed.class, byName.reversed()));

        System.out.println("\n③ 시간에 기대는 테스트 — 오늘 " + LocalDate.now() + " (" + LocalDate.now().getDayOfWeek() + ")");
        System.out.println("   시스템 시계로:  " + run(WeekendTestNow.class, null));
        PriceCalculator sat = new PriceCalculator(Clock.fixed(Instant.parse("2026-10-31T03:00:00Z"), ZoneId.of("Asia/Seoul")));
        PriceCalculator wed = new PriceCalculator(PriceTest.WED);
        System.out.println("   고정 시계: 수요일 회원 " + wed.finalPrice(10_000, true) + "원, 토요일 회원 " + sat.finalPrice(10_000, true) + "원");
        System.out.println("   토요일로 고정한 테스트: " + run(WeekendTest.class, byName));
        System.out.println("   (0.10 + 0.20 = " + (0.10 + 0.20) + ", 1 - 그 값 = " + (1 - (0.10 + 0.20)) + ", × 700 = " + 700 * (1 - (0.10 + 0.20)) + ")");

        System.out.println("\n④ 피라미드의 층별 비용 — 같은 '할인 계산'을 세 층에서 확인");
        pyramid();
    }

    static void pyramid() throws Exception {
        PriceCalculator calc = new PriceCalculator(PriceTest.WED);
        int n = 2000;
        for (int round = 0; round < 2; round++) {
            long t = System.nanoTime();
            for (int i = 0; i < n; i++) if (calc.finalPrice(10_000, true) != 9_000) throw new AssertionError();
            double unit = (System.nanoTime() - t) / 1e3 / n;

            var server = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/price", ex -> {
                byte[] body = String.valueOf(calc.finalPrice(10_000, true)).getBytes();
                ex.sendResponseHeaders(200, body.length);
                ex.getResponseBody().write(body);
                ex.close();
            });
            server.start();
            HttpClient client = HttpClient.newHttpClient();
            URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/price");
            int m = 200;
            t = System.nanoTime();
            for (int i = 0; i < m; i++) if (!client.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString()).body().equals("9000")) throw new AssertionError();
            double http = (System.nanoTime() - t) / 1e3 / m;
            server.stop(0);
            client.close();

            int k = 3;
            t = System.nanoTime();
            for (int i = 0; i < k; i++) {
                Process p = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-version").redirectErrorStream(true).start();
                p.getInputStream().readAllBytes();
                p.waitFor();
            }
            double proc = (System.nanoTime() - t) / 1e3 / k;
            if (round == 1) {
                System.out.printf("   단위(메서드 호출)          %,12.2f µs/건%n", unit);
                System.out.printf("   통합(같은 JVM, HTTP 왕복)  %,12.2f µs/건  (%,.0f배)%n", http, http / unit);
                System.out.printf("   E2E 흉내(JVM 하나 띄우기)  %,12.2f µs/건  (%,.0f배)%n", proc, proc / unit);
            }
        }
    }
}
