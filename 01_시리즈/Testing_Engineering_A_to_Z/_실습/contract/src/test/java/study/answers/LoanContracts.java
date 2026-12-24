package study.answers;

import au.com.dius.pact.consumer.ConsumerPactBuilder;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.core.matchers.ResponseMatching;
import au.com.dius.pact.core.model.*;

import java.util.*;

/** 연습문제 25. 도서관 대출 응답을 바꿨을 때 세 계약이 어떻게 판정하는지 Pact의 비교기로 확인해요. */
public class LoanContracts {
    static final String NOW = "{\"loanId\":\"L1\",\"title\":\"어린 왕자\",\"dueDate\":\"2026-12-24\",\"fineWon\":0}";

    static RequestResponsePact contract(String consumer, PactDslJsonBody body) {
        return new ConsumerPactBuilder(consumer).hasPactWith("대출 API").uponReceiving("대출 조회").path("/loans/L1").method("GET")
                .willRespondWith().status(200).body(body).toPact(RequestResponsePact.class);
    }

    public static void main(String[] args) {
        var contracts = new LinkedHashMap<String, RequestResponsePact>();
        contracts.put("대출 앱", contract("대출 앱", new PactDslJsonBody().stringType("loanId", "L1").stringType("dueDate", "2026-12-24")));
        contracts.put("반납 알림", contract("반납 알림", new PactDslJsonBody().stringMatcher("dueDate", "\\d{4}-\\d{2}-\\d{2}", "2026-12-24")));
        contracts.put("독서 통계", contract("독서 통계", new PactDslJsonBody().stringType("title", "어린 왕자")));

        var changes = new LinkedHashMap<String, String>();
        changes.put("그대로", NOW);
        changes.put("fineWon을 지움", NOW.replace(",\"fineWon\":0", ""));
        changes.put("dueDate에 시각을 붙임", NOW.replace("2026-12-24", "2026-12-24T23:59:59"));
        changes.put("title이 null", NOW.replace("\"어린 왕자\"", "null"));
        changes.put("branch를 더함", NOW.replace("}", ",\"branch\":\"마포\"}"));

        changes.forEach((name, json) -> {
            var told = new ArrayList<String>();
            contracts.forEach((who, pact) -> {
                var actual = new Response(200, new HashMap<>(Map.of("Content-Type", List.of("application/json; charset=UTF-8"))), OptionalBody.body(json.getBytes(), ContentType.getJSON()));
                told.add(who + "=" + (ResponseMatching.responseMismatches(pact, pact.getInteractions().get(0).asSynchronousRequestResponse(), actual).isEmpty() ? "지킴" : "깨짐"));
            });
            System.out.println(name + ": " + told);
        });
    }
}
