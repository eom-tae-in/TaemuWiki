package study.http;

import study.unlock.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

/** 자물쇠 장치에 HTTP로 말하는 어댑터. 결함을 하나씩 켤 수 있어요. */
public class LockClient implements Device {
    public enum Bug { 없음, 필드_이름이_틀림, 거절을_성공으로_읽음, 시간_제한이_없음, 끊긴_연결을_못_다룸 }

    private final HttpClient client = HttpClient.newHttpClient();
    private final URI base;
    private final Duration limit;
    private final Bug bug;

    public LockClient(URI base, Duration limit, Bug bug) { this.base = base; this.limit = limit; this.bug = bug; }

    // #region send
    @Override public void send(String command) throws TimeoutException {
        String field = bug == Bug.필드_이름이_틀림 ? "command_id" : "commandId";
        var body = "{\"" + field + "\":\"" + command + "\",\"action\":\"OPEN\"}";
        var reply = call(HttpRequest.newBuilder(base.resolve("/commands"))
                .header("Content-Type", "application/json").POST(BodyPublishers.ofString(body)));

        if (reply.statusCode() != 200 && bug != Bug.거절을_성공으로_읽음)
            throw new LockRefused(reply.statusCode(), reply.body());
    }
    // #endregion

    @Override public Result lookup(String command) {
        try {
            var reply = call(HttpRequest.newBuilder(base.resolve("/commands/" + command)).GET());
            return reply.statusCode() == 200 && reply.body().contains("\"OPENED\"") ? Result.OPENED : Result.PENDING;
        } catch (TimeoutException e) { return Result.PENDING; }
    }

    // #region call
    private HttpResponse<String> call(HttpRequest.Builder request) throws TimeoutException {
        if (bug != Bug.시간_제한이_없음) request.timeout(limit);
        try {
            return client.send(request.build(), BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            throw new TimeoutException("응답 없음");
        } catch (IOException e) {                       // 끊겼어요. 처리됐는지는 몰라요
            if (bug == Bug.끊긴_연결을_못_다룸) throw new IllegalStateException(e);
            throw new TimeoutException("연결 끊김");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
    // #endregion

    /** 장치가 분명히 거절했어요. 응답이 없는 것과 달라요. */
    public static class LockRefused extends RuntimeException {
        public LockRefused(int status, String body) { super(status + " " + body); }
    }
}
