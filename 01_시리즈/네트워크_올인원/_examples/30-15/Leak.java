import java.io.*;
import java.net.*;
import java.util.*;

/** 답을 받고 닫지 않는 코드와 닫는 코드. java Leak 주소 포트 [close=no|yes] [n=20] [hold=초] */
class Leak {
    static final List<Socket> forgotten = new ArrayList<>();
    public static void main(String[] a) throws Exception {
        var o = new HashMap<>(Map.of("close", "no", "n", "20", "hold", "10")); for (int i = 2; i < a.length; i++) { var kv = a[i].split("=", 2); o.put(kv[0], kv[1]); }
        for (int i = 0; i < Integer.parseInt(o.get("n")); i++) {
            var s = new Socket(a[0], Integer.parseInt(a[1]));
            s.getOutputStream().write(("GET /status?code=500 HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n").getBytes());
            String line = new BufferedReader(new InputStreamReader(s.getInputStream())).readLine();
            if (o.get("close").equals("no") && line.contains("500")) { forgotten.add(s); continue; }     // 오류일 때 닫는 것을 빠뜨렸어요
            s.close();
        }
        System.out.println("다 불렀어요"); Thread.sleep(1000L * Integer.parseInt(o.get("hold")));
    }
}
