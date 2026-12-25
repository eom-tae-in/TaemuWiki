package ride.remote;

import java.net.http.HttpClient;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.*;
import ride.rental.RentalReturned;
import ride.rewards.ConflictingFact;

/** 보상 서비스에 말하는 유일한 곳. 우리 타입을 약속의 모양으로 바꾸고, 실패를 우리 말로 바꿔요. */
@Component
class RewardClient {
    record Returned(int schemaVersion, int epoch, String eventId, String tenant, String rentalId, String rider, String bike, Instant returnedAt, String station) { }
    record Line(String rental, String purpose, String rider, String fact, String policy, int points, int seq) { }
    record Answer(String result, String status, String policy, Line line) { }
    record Quote(String status, String policy, int points) { }
    record Turn(boolean mine, int epoch, List<Line> lines) { }

    private final RestClient http;
    RewardClient(@Value("${rewards.url}") String url) {
        //#region client
        var client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(300)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofMillis(500));
        http = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        //#endregion
    }
    private static Returned body(RentalReturned e, int epoch) { return new Returned(2, epoch, e.eventId(), e.tenant(), e.rentalId(), e.rider(), e.bike(), e.returnedAt(), e.station()); }

    //#region pay
    Answer pay(RentalReturned e, int epoch) {
        try {
            return http.post().uri("/returns").body(body(e, epoch))
                    .retrieve().body(Answer.class);
        } catch (HttpClientErrorException.Conflict x) {
            throw new ConflictingFact("보상: 같은 지급인데 내용이 달라요");
        } catch (HttpStatusCodeException x) {
            throw new IllegalStateException("보상: " + x.getStatusCode());
        } catch (ResourceAccessException x) {
            // 안 갔을 수도, 했는데 답을 못 들었을 수도 있어요
            throw new IllegalStateException("보상의 답을 못 들었어요");
        }
    }
    //#endregion
    Quote quote(RentalReturned e) { return http.post().uri("/quotes").body(body(e, 0)).retrieve().body(Quote.class); }
    List<Line> turn(String tenant, boolean mine, int epoch, List<Line> handed) { return http.post().uri("/tenants/{t}/turn", tenant).body(new Turn(mine, epoch, handed)).retrieve().body(new ParameterizedTypeReference<>() { }); }
    List<Line> changes(String tenant, String rider) { return http.get().uri("/tenants/{t}/wallets/{r}/changes", tenant, rider).retrieve().body(new ParameterizedTypeReference<>() { }); }
}
