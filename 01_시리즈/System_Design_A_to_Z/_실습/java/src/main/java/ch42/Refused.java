package ch42;

import static lab.Lab.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;

/** 약속보다 열 배 큰 파일을 300번 올려요. 저장소는 늘 거절하는데, 앱이 늘 403을 볼까요? */
public class Refused {
    public static void main(String[] a) throws Exception {
        Store.fresh(); byte[] big = new byte[500_000]; int refused = 0, cut = 0, other = 0;
        for (int i = 0; i < 300; i++) {
            var url = Store.uploadUrl("report/F1/P1", "image/jpeg", 50_000, Duration.ofMinutes(5)).url().toString();
            var ask = HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "image/jpeg").header("If-None-Match", "*").PUT(HttpRequest.BodyPublishers.ofByteArray(big)).build();
            try { if (Signed.http().send(ask, HttpResponse.BodyHandlers.discarding()).statusCode() == 403) refused++; else other++; }
            catch (java.io.IOException gone) { cut++; }
        }
        say("약속보다 큰 파일을 300번: 403을 봄 %d번, 답 없이 끊김 %d번, 그 밖 %d번", refused, cut, other);
    }
}
