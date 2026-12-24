package study.ch25;

import com.jayway.jsonpath.JsonPath;

import java.net.URI;
import java.net.http.*;

/** 앱의 통신 코드. 승인 번호와 상태만 읽어요. */
class AppClient {
    static String approve(String base, String bike) throws Exception {
        String body = Http.post(base, bike);
        String state = JsonPath.read(body, "$.state");
        return "승인 " + JsonPath.read(body, "$.approvalId") + ", " + (state.equals("HELD") ? "잠금을 여는 중" : "기다리는 중");
    }
    static class Http {
        static String post(String base, String bike) throws Exception {
            var request = HttpRequest.newBuilder(URI.create(base + "/tenants/A/approvals")).header("Content-Type", "application/json")
                    .header("Authorization", "Bearer test-U1").header("Idempotency-Key", "k1")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"" + bike + "\"}")).build();
            var reply = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build().send(request, HttpResponse.BodyHandlers.ofString());
            return reply.body();
        }
    }
}
