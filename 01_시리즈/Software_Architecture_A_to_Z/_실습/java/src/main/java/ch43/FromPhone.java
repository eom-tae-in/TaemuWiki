package ch43;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import remote.RentalSide;
import tools.jackson.databind.json.JsonMapper;

/** 휴대폰이 네 서비스에 직접 묻는 것과, 화면용 창구(BFF) 하나에 묻는 것. 휴대폰의 왕복은 120ms, 서버끼리는 2ms예요. */
public class FromPhone {
    static final JsonMapper JSON = JsonMapper.builder().build(); static final int PHONE = 120, INSIDE = 2; static final int[] ports = new int[4]; static int calls, bytes; static int bff;
    static byte[] big(int i) { var m = new TreeMap<String, Object>(); m.put("title", "내용 " + i); m.put("points", 1200 + i); for (int k = 0; k < 40; k++) m.put("detail" + k, "화면에 안 쓰는 값 " + k); return JSON.writeValueAsBytes(m); }
    static HttpServer serve(java.util.function.Supplier<byte[]> body) throws Exception { var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newCachedThreadPool()); s.createContext("/", x -> { nap(Integer.parseInt(x.getRequestHeaders().getFirst("X-Trip"))); byte[] b = body.get(); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); }); s.start(); return s; }
    static CompletableFuture<byte[]> get(int port, int trip) { return RentalSide.HTTP.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).header("X-Trip", "" + trip).build(), HttpResponse.BodyHandlers.ofByteArray()).thenApply(HttpResponse::body); }
    static byte[] phone(int port) { calls++; byte[] b = get(port, PHONE).join(); bytes += b.length; return b; }

    //#region bff
    /** 화면에 쓰는 두 칸만 골라 한 번에 줘요. 규칙은 여기 두지 않아요. */
    static byte[] forPhone() {
        var parts = Arrays.stream(ports).mapToObj(p -> get(p, INSIDE)).toList();
        var screen = parts.stream().map(f -> JSON.readTree(f.join()))
                .map(n -> Map.of("title", n.get("title"),
                        "points", n.get("points")))
                .toList();
        return JSON.writeValueAsBytes(screen);
    }
    //#endregion
    static void show(int[] w, String name, Runnable screen) { screen.run(); calls = bytes = 0; long t = System.nanoTime(); screen.run(); row(w, name, calls + "번", "%,d바이트".formatted(bytes), "%.2f초".formatted((System.nanoTime() - t) / 1e9)); }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 4; i++) { int n = i; ports[i] = serve(() -> big(n)).getAddress().getPort(); } bff = serve(FromPhone::forPhone).getAddress().getPort();
        int[] w = {32, 18, 16}; row(w, "휴대폰이 묻는 곳", "휴대폰의 요청", "받은 양", "화면이 뜬 때");
        show(w, "네 서비스에 차례로", () -> { for (int p : ports) phone(p); });
        show(w, "네 서비스에 함께", () -> { var all = Arrays.stream(ports).mapToObj(p -> get(p, PHONE)).toList(); for (var f : all) { calls++; bytes += f.join().length; } });
        show(w, "화면용 창구 하나에", () -> phone(bff));
        System.exit(0);
    }
}
