import java.io.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 05장: 자바가 이름을 얼마나 기억하나, 이어 둔 연결은 어디로 가나. java Names.java lookup|keep|held */
public class Names {
    static final long T0 = System.nanoTime();
    static String at() { return "%2d초".formatted((System.nanoTime() - T0) / 1_000_000_000); }

    //#region lookup
    static void lookup(int seconds) throws Exception {
        String before = "";
        for (int i = 0; i < seconds; i++) {
            var now = InetAddress.getByName("ride.test").getHostAddress();
            if (!now.equals(before)) System.out.println("  " + at() + "  " + now);
            before = now;
            Thread.sleep(1000);
        }
    }
    //#endregion lookup

    //#region keep
    static void keep(int seconds) throws Exception {
        var http = HttpClient.newHttpClient();              // 연결을 이어 둬요
        var ask = HttpRequest.newBuilder(URI.create("http://ride.test:8080/"))
                             .timeout(Duration.ofSeconds(2)).build();
        String before = "";
        for (int i = 0; i < seconds; i++) {
            var who = http.send(ask, HttpResponse.BodyHandlers.ofString()).body();
            if (!who.equals(before)) System.out.println("  " + at() + "  " + who);
            before = who;
            Thread.sleep(1000);
        }
    }
    //#endregion keep

    //#region held
    static void held(int seconds) throws Exception {        // DB 연결 풀처럼 연결 하나를 쥐고 있어요
        String before = "";
        try (var line = new Socket("ride.test", 8080)) {
            var out = line.getOutputStream();
            var in = new BufferedReader(new InputStreamReader(line.getInputStream(), UTF_8));
            for (int i = 0; i < seconds; i++) {
                out.write("GET / HTTP/1.1\r\nHost: ride.test\r\n\r\n".getBytes(UTF_8));
                while (!in.readLine().isEmpty()) { }        // 머리글은 지나가요
                var who = new char[4]; in.read(who);
                var now = new String(who);
                if (!now.equals(before)) System.out.println("  " + at() + "  " + now);
                before = now;
                Thread.sleep(1000);
            }
        }
        System.out.println("  " + at() + "  아직도 " + before);
    }
    //#endregion held

    public static void main(String[] a) throws Exception {
        int n = Integer.parseInt(a[1]);
        switch (a[0]) { case "lookup" -> lookup(n); case "keep" -> keep(n); default -> held(n); }
    }
}
