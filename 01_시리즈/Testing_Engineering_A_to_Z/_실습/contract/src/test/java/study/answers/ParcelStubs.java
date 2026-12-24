package study.answers;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.util.*;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;

/** 연습문제 24. 택배 조회의 결함 넷을 테스트 셋이 잡는지 돌려 봐요. */
public class ParcelStubs {
    enum Bug { 없음, 번호를_엉뚱한_이름으로_보냄, 없는_운송장을_배송_중으로_읽음, 잠시_고장을_없는_운송장으로_읽음, 끊기면_예외가_그대로_나옴 }

    static String track(String base, String invoice, Bug bug) throws Exception {
        var uri = URI.create(base + "/parcels?" + (bug == Bug.번호를_엉뚱한_이름으로_보냄 ? "no" : "invoice") + "=" + invoice);
        HttpResponse<String> reply;
        try { reply = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString()); }
        catch (IOException e) { if (bug == Bug.끊기면_예외가_그대로_나옴) throw e; return "나중에 다시"; }
        if (reply.statusCode() == 200) return reply.body();
        if (reply.statusCode() == 404) return bug == Bug.없는_운송장을_배송_중으로_읽음 ? "배송 중" : "없는 운송장";
        return bug == Bug.잠시_고장을_없는_운송장으로_읽음 ? "없는 운송장" : "나중에 다시";
    }

    interface Check { boolean ok(WireMockServer s, Bug bug) throws Exception; }

    public static void main(String[] args) {
        var tests = new LinkedHashMap<String, Check>();
        tests.put("무엇이든 200", (s, b) -> { s.stubFor(any(anyUrl()).willReturn(ok("배송 중"))); return track(s.baseUrl(), "P1", b).equals("배송 중"); });
        tests.put("번호가 맞을 때만 200", (s, b) -> { s.stubFor(get(urlPathEqualTo("/parcels")).withQueryParam("invoice", equalTo("P1")).willReturn(ok("배송 중"))); return track(s.baseUrl(), "P1", b).equals("배송 중"); });
        tests.put("404", (s, b) -> { s.stubFor(any(anyUrl()).willReturn(notFound())); return track(s.baseUrl(), "P9", b).equals("없는 운송장"); });
        tests.put("503", (s, b) -> { s.stubFor(any(anyUrl()).willReturn(serviceUnavailable())); return track(s.baseUrl(), "P1", b).equals("나중에 다시"); });
        tests.put("끊김", (s, b) -> { s.stubFor(any(anyUrl()).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER))); return track(s.baseUrl(), "P1", b).equals("나중에 다시"); });

        var server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        for (Bug bug : Bug.values()) {
            var told = new ArrayList<String>();
            tests.forEach((name, check) -> {
                server.resetAll();
                boolean ok; try { ok = check.ok(server, bug); } catch (Exception e) { ok = false; }
                told.add(name + "=" + (ok ? "통과" : "실패"));
            });
            System.out.println(bug + ": " + told);
        }
        server.stop();
    }
}
