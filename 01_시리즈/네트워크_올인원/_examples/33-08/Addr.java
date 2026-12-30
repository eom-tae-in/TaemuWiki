import java.net.*;
import java.util.*;

/** 주소를 글자로 다룰 때 IPv6에서 깨지는 곳을 봐요.   java Addr.java */
public class Addr {
    /** 요청 수를 셀 단위: IPv4는 주소 하나, IPv6는 앞 64비트(집이나 휴대전화 하나가 받는 묶음) */
    static String who(String text) {
        InetAddress ip = InetAddress.ofLiteral(text);          // 이름 조회 없이 글자만 읽어요(JDK 22부터)
        if (ip instanceof Inet4Address) return ip.getHostAddress();
        byte[] b = ip.getAddress(); Arrays.fill(b, 8, 16, (byte) 0);
        try { return InetAddress.getByAddress(b).getHostAddress() + "/64"; } catch (UnknownHostException e) { throw new IllegalArgumentException(e); }
    }
    static boolean same(String a, String b) { return InetAddress.ofLiteral(a).equals(InetAddress.ofLiteral(b)); }

    public static void main(String[] args) throws Exception {
        String nginx = "2001:db8:1:1::10", java = InetAddress.ofLiteral(nginx).getHostAddress();
        System.out.println("getHostAddress  " + java);
        System.out.println("글자로 비교     " + nginx.equals(java) + ", 주소로 비교 " + same(nginx, java));
        String peer = "[2001:db8:1:1::10]:53124";
        System.out.println("split(\":\")[0]   " + peer.split(":")[0]);
        URI u = URI.create("http://" + peer + "/");
        System.out.println("URI             " + u.getHost() + " , " + u.getPort());
        System.out.println("::ffff:192.0.2.1 " + InetAddress.ofLiteral("::ffff:192.0.2.1").getClass().getSimpleName());
        for (String s : List.of("2001:db8:1:1::1001", "2001:db8:1:1::1002", "2001:db8:1:2::10", "203.0.113.64")) System.out.println("who " + s + " = " + who(s));
        System.out.println("가장 긴 글자    " + "ffff:ffff:ffff:ffff:ffff:ffff:255.255.255.255".length());
    }
}
