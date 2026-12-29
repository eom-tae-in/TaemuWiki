package ch14;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.*;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;

/** 아무 설정도 안 한 HTTP 클라이언트 안에도 풀이 있어요. 100ms짜리 호출 100건을 한꺼번에 보내 봐요. */
public class HiddenPool {
    static void run(String title, CloseableHttpClient client, String url, AtomicInteger most) throws Exception {
        most.set(0);
        try (client; var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            long t = System.nanoTime();
            for (int i = 0; i < 100; i++) threads.submit(() -> client.execute(new HttpGet(url), r -> r.getCode()));
            threads.shutdown(); threads.awaitTermination(1, TimeUnit.MINUTES);
            say("%-20s 한꺼번에 최대 %3d건, 모두 끝나기까지 %5dms", title, most.get(), (System.nanoTime() - t) / 1_000_000);
        }
    }
    public static void main(String[] a) throws Exception {
        var now = new AtomicInteger(); var most = new AtomicInteger();
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 1024); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { most.accumulateAndGet(now.incrementAndGet(), Math::max);
            try (x) { Thread.sleep(100); x.sendResponseHeaders(204, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } finally { now.decrementAndGet(); } });
        s.start(); var url = "http://127.0.0.1:" + s.getAddress().getPort() + "/";
        // #region two
        run("설정 안 함", HttpClients.createDefault(), url, most);
        run("한 주소에 50개까지", HttpClients.custom().setConnectionManager(
            PoolingHttpClientConnectionManagerBuilder.create()
                .setMaxConnPerRoute(50).setMaxConnTotal(100).build()).build(), url, most);
        // #endregion
        System.exit(0);
    }
}
