package study.desk;

import java.io.FileWriter;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.*;

/** 반납을 한 메서드에 다 넣은 코드예요. 시험하려면 시계, 파일, 장치 서버가 모두 진짜로 있어야 해요. */
public class AllInOneReturn {
    // #region all
    public long giveBack(String rentalId, Instant startedAt) throws Exception {
        Instant now = Instant.now();                                            // 시간
        Instant freeUntil = startedAt.plusSeconds(3600);
        long over = Math.max(0, Duration.between(freeUntil, now).toSeconds());  // 정책 계산
        long won = over == 0 ? 0 : 200 * (1 + (over - 1) / 600);

        try (var ledger = new FileWriter("/var/lib/bike/ledger.csv", true)) {   // 저장
            ledger.write(rentalId + "," + won + "\n");
        }
        URI lock = URI.create("http://device.internal/lock/" + rentalId);       // 외부 명령
        var request = HttpRequest.newBuilder(lock).build();
        HttpClient.newHttpClient().send(request, BodyHandlers.discarding());
        return won;
    }
    // #endregion
}
