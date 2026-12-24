package study.unlock;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

/** 진짜 HTTP로 장치에게 말하는 어댑터. */
public class HttpDevice implements Device {
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
    private final URI base;
    private final Duration readLimit;

    public HttpDevice(URI base, Duration readLimit) { this.base = base; this.readLimit = readLimit; }

    // #region http
    @Override public void send(String command) throws TimeoutException {
        var body = BodyPublishers.ofString("{\"commandId\":\"" + command + "\",\"action\":\"OPEN\"}");
        var reply = call(request("/commands").header("Content-Type", "application/json").POST(body));
        if (reply.statusCode() != 200)
            throw new IllegalStateException("장치가 거절했어요: " + reply.statusCode() + " " + reply.body());
    }

    @Override public Result lookup(String command) {
        try {
            var reply = call(request("/commands/" + command).GET());
            return reply.statusCode() == 200 && reply.body().contains("\"OPENED\"") ? Result.OPENED : Result.PENDING;
        } catch (TimeoutException noReply) {
            return Result.PENDING;                       // 물어봐도 답이 없으면 여전히 몰라요
        }
    }
    // #endregion

    private HttpRequest.Builder request(String path) { return HttpRequest.newBuilder(base.resolve(path)).timeout(readLimit); }

    private HttpResponse<String> call(HttpRequest.Builder request) throws TimeoutException {
        try {
            return client.send(request.build(), BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new TimeoutException("응답 없음");
        } catch (IOException e) {
            throw new TimeoutException("연결 실패: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
