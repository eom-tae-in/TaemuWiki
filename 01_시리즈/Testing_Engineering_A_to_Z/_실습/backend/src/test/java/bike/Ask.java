package bike;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.*;
import org.springframework.test.web.servlet.client.RestTestClient;

/** 승인 요청을 보내는 도우미. 본문은 글자 그대로 받아요. */
public class Ask {
    // #region mvc
    /** MockMvc로 보내요. 토큰이나 키가 null이면 그 헤더를 빼요. */
    public static MvcTestResult approval(MockMvcTester mvc, String tenant, String token,
                                         String key, String type, String body) {
        var request = mvc.post().uri("/tenants/" + tenant + "/approvals");
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (key != null) request.header("Idempotency-Key", key);
        return request.contentType(type).content(body).exchange();
    }
    // #endregion

    public static MvcTestResult approval(MockMvcTester mvc, String tenant, String token) {
        return approval(mvc, tenant, token, "k1", "application/json", Json.B17);
    }

    // #region client
    /** RestTestClient로 보내요. MockMvc에도 실제 포트에도 쓸 수 있어요. */
    public static RestTestClient.ResponseSpec approval(RestTestClient client, String tenant, String key) {
        return client.post().uri("/tenants/" + tenant + "/approvals")
                .header("Authorization", "Bearer test-U1").header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON).body(Json.B17).exchange();
    }
    // #endregion
}
