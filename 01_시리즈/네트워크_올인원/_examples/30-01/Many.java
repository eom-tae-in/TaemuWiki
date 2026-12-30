import java.io.*;
import java.net.*;
import java.util.*;

/** 연결을 잇따라 여러 번 맺어요. java Many 주소 포트 [n=200 keep=no every=0 hold=0 say=yes first=me]
    keep=yes면 닫지 않고 모아 둬요. first=server면 요청을 보내고 서버가 닫을 때까지 읽어요. 처음 실패한 때와 까닭을 적고, 이름 찾기와 파일 열기도 되는지 봐요 */
class Many {
    static String tryIt(java.util.concurrent.Callable<?> c) { try { c.call(); return "됨"; } catch (Exception e) { return e.toString(); } }
    public static void main(String[] a) throws Exception {
        var o = new HashMap<>(Map.of("n", "200", "keep", "no", "every", "0", "hold", "0", "say", "yes", "first", "me"));
        for (int i = 2; i < a.length; i++) { var kv = a[i].split("=", 2); o.put(kv[0], kv[1]); }
        var to = new InetSocketAddress(InetAddress.getByName(a[0]), Integer.parseInt(a[1])); var held = new ArrayList<Socket>(); int ok = 0, bad = 0; String why = null; long t = System.nanoTime();
        for (int i = 1; i <= Integer.parseInt(o.get("n")); i++) {
            var s = new Socket();
            try { s.connect(to, 2000); if (o.get("first").equals("server")) { s.getOutputStream().write("GET / HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n".getBytes()); s.getInputStream().readAllBytes(); } ok++; if (o.get("keep").equals("yes")) held.add(s); else s.close(); }
            catch (IOException e) { bad++; if (why == null) { why = e.toString(); System.out.printf("%d번째에 처음 실패 (%.1f초 뒤)  %s%n", i, (System.nanoTime() - t) / 1e9, why); } s.close(); if (o.get("keep").equals("yes")) break; }
            Thread.sleep(Integer.parseInt(o.get("every")));
        }
        System.out.printf("성공 %d, 실패 %d%n", ok, bad);
        if (o.get("keep").equals("yes") && o.get("say").equals("yes")) {
            System.out.println("이름 찾기: " + tryIt(() -> InetAddress.getByName("db.prod.internal")));
            System.out.println("파일 열기: " + tryIt(() -> new FileInputStream("/etc/hostname")));
        }
        Thread.sleep(1000L * Integer.parseInt(o.get("hold")));
    }
}
