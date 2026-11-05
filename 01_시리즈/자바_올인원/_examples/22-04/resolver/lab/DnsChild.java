package lab;

import java.net.*;
import java.security.Security;
import java.util.*;

/** AddrLab이 설정을 바꿔 가며 따로 띄우는 자식 JVM. 첫 InetAddress 사용 전에 캐시 설정을 정해요. */
public class DnsChild {
    public static void main(String[] args) throws Exception {
        String part = args[0];
        if (args.length > 1) Security.setProperty("networkaddress.cache.ttl", args[1]);
        if (args.length > 2) Security.setProperty("networkaddress.cache.stale.ttl", args[2]);
        FakeDns.RECORDS.put("shop.test", "10.0.0.1");
        FakeDns.RECORDS.put("alias.test", "10.0.0.1");
        FakeDns.RECORDS.put("other.test", "10.0.0.9");
        switch (part) {
            case "cache" -> cache();
            case "expire" -> expire();
            case "negative" -> negative();
            case "url" -> url();
        }
    }

    static String ask(String host) {
        try { return InetAddress.getByName(host).getHostAddress(); }
        catch (UnknownHostException e) { return "UnknownHostException"; }
    }

    static void cache() {
        System.out.println("  설정: networkaddress.cache.ttl = " + Security.getProperty("networkaddress.cache.ttl") + " (기본 — 보안 관리자가 없으면 30초)");
        System.out.println("  1) shop.test → " + ask("shop.test") + "   DNS 질의 누적 " + FakeDns.LOG.size());
        FakeDns.RECORDS.put("shop.test", "10.0.0.2");
        System.out.println("  DNS에서 shop.test를 10.0.0.2로 바꿈");
        System.out.println("  2) shop.test → " + ask("shop.test") + "   DNS 질의 누적 " + FakeDns.LOG.size() + "  ← 캐시가 옛 주소를 줌");
        System.out.println("  3) 10.0.0.5(숫자 주소) → " + ask("10.0.0.5") + "   DNS 질의 누적 " + FakeDns.LOG.size() + "  ← 숫자는 묻지 않음");
        try {
            int before = FakeDns.LOG.size();
            InetAddress lit = InetAddress.getByName("10.0.0.9");
            System.out.println("  4) 숫자로 만든 주소의 toString = \"" + lit + "\", getHostName() = " + lit.getHostName() + "   질의 " + FakeDns.LOG.subList(before, FakeDns.LOG.size()) + "  ← 역방향 조회 + 그 이름을 다시 정방향 확인");
        } catch (UnknownHostException e) { throw new RuntimeException(e); }
    }

    static void expire() throws Exception {
        System.out.println("  설정: ttl = " + Security.getProperty("networkaddress.cache.ttl") + "초, stale.ttl = " + Security.getProperty("networkaddress.cache.stale.ttl") + "초");
        System.out.println("  1) shop.test → " + ask("shop.test") + "   질의 " + FakeDns.LOG.size());
        FakeDns.RECORDS.put("shop.test", "10.0.0.2");
        Thread.sleep(1200);
        System.out.println("  DNS 변경 후 1.2초 → " + ask("shop.test") + "   질의 " + FakeDns.LOG.size() + "  ← TTL이 지나 다시 물음");
        FakeDns.down = true;
        Thread.sleep(1200);
        System.out.println("  DNS 장애 + 1.2초 → " + ask("shop.test") + "   질의 " + FakeDns.LOG.size() + "  ← " + (Security.getProperty("networkaddress.cache.stale.ttl") == null ? "실패" : "실패했지만 지난 답(stale)을 계속 씀"));
    }

    static void negative() throws Exception {
        System.out.println("  설정: networkaddress.cache.negative.ttl = " + Security.getProperty("networkaddress.cache.negative.ttl") + "초");
        System.out.println("  1) new.test → " + ask("new.test") + "   질의 " + FakeDns.LOG.size());
        FakeDns.RECORDS.put("new.test", "10.0.0.3");
        System.out.println("  DNS에 new.test 등록");
        System.out.println("  2) new.test → " + ask("new.test") + "   질의 " + FakeDns.LOG.size() + "  ← '없다'는 답도 캐시돼서 묻지도 않음");
    }

    @SuppressWarnings("deprecation")
    static void url() throws Exception {
        URL a = new URL("http://shop.test/orders"), b = new URL("http://alias.test/orders"), c = new URL("http://other.test/orders");
        System.out.println("  URL 세 개를 만든 뒤 DNS 질의 " + FakeDns.LOG.size() + "번");
        System.out.println("  shop.test URL equals alias.test URL → " + a.equals(b) + "   질의 " + FakeDns.LOG + "  ← 같은 IP라 '같다'");
        Set<URL> set = new HashSet<>(List.of(a, b, c));
        System.out.println("  HashSet<URL>에 3개 넣기 → 크기 " + set.size() + "   질의 누적 " + FakeDns.LOG.size());
        URI ua = URI.create("http://shop.test/orders"), ub = URI.create("http://alias.test/orders");
        int before = FakeDns.LOG.size();
        System.out.println("  같은 비교를 URI로 → " + ua.equals(ub) + ", HashSet<URI> 크기 " + new HashSet<>(List.of(ua, ub, URI.create("http://other.test/orders"))).size() + "   추가 질의 " + (FakeDns.LOG.size() - before));
        FakeDns.down = true;
        URL d = new URL("http://down.test/x"), e = new URL("http://down2.test/x");
        long t0 = System.nanoTime();
        boolean eq = d.equals(e);
        System.out.printf("  DNS가 죽었을 때 다른 이름 URL equals → %s (%.1f ms, 질의 %s)%n", eq, (System.nanoTime() - t0) / 1e6, FakeDns.LOG.subList(FakeDns.LOG.size() - 2, FakeDns.LOG.size()));
    }
}
