package study.ch25;

import com.jayway.jsonpath.JsonPath;

/** 정산 서비스의 통신 코드. 자전거 번호와 버전만 읽어요. */
class SettlementClient {
    static String approve(String base, String bike) throws Exception {
        String body = AppClient.Http.post(base, bike);
        int version = JsonPath.read(body, "$.heldVersion");
        return JsonPath.read(body, "$.bikeId") + "@" + version;
    }
}
