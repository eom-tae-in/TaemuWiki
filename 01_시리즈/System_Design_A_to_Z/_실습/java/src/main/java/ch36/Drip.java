package ch36;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.concurrent.*;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.*;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.util.Timeout;

/** 상대가 0.3초마다 한 글자씩 보내요. "읽기 타임아웃 0.5초"는 이 답을 언제 포기할까요? */
public class Drip {
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { x.sendResponseHeaders(200, 10); for (int i = 0; i < 10; i++) { Thread.sleep(300); x.getResponseBody().write('.'); x.getResponseBody().flush(); } } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        s.start(); String url = "http://127.0.0.1:" + s.getAddress().getPort() + "/";
        var client = HttpClients.custom().setDefaultRequestConfig(RequestConfig.custom().setResponseTimeout(Timeout.ofMilliseconds(500)).build()).disableAutomaticRetries().build();
        var alarm = Executors.newScheduledThreadPool(1);
        for (boolean whole : new boolean[] {false, true}) {
            // #region whole
            var ask = new HttpGet(url);
            if (whole) alarm.schedule(ask::cancel, 800, TimeUnit.MILLISECONDS);    // 통째로 0.8초
            // #endregion
            long t = System.nanoTime(); String end;
            try { end = "답 " + client.execute(ask, r -> EntityUtils.toString(r.getEntity())).length() + "글자를 받음"; } catch (Exception e) { end = "포기함"; }
            say("%s%,5dms   %s", pad(whole ? "전체 0.8초를 더함" : "읽기 타임아웃 0.5초만", 24), (System.nanoTime() - t) / 10_000_000 * 10, end);
        }
        System.exit(0);
    }
}
