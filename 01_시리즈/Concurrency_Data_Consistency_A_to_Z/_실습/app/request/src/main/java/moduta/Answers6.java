package moduta;

import static moduta.Each.*;

import java.util.*;
import java.util.concurrent.Future;
import tools.jackson.databind.ObjectMapper;

/** 6부 연습문제의 답을 직접 확인해요. */
class Answers6 {
    // #region normalize
    record Input(String bikeId) { }
    static Input normalize(String body) {
        var json = new ObjectMapper().readTree(body);
        return new Input(json.path("bikeId").asString().strip());   // 뜻만 남겨요
    }
    // #endregion
    public static void main(String[] args) throws Exception {
        String first = "{\"bikeId\":\"B17\",\"app\":\"3.1\"}", again = "{ \"app\":\"3.2\", \"bikeId\":\"B17\" }";
        say("글자 그대로 비교: %s, 뜻만 비교: %s", first.equals(again) ? "같음" : "다름", normalize(first).equals(normalize(again)) ? "같음" : "다름");
        for (var db : Service.DBS.entrySet()) {
            System.out.println("[" + db.getValue() + "]");
            try (var s = new Service(db.getKey(), "conditional", "--moduta.flow=reserve", "--moduta.lease-seconds=1")) {
                Service.Hooks.beforeAttempt = c -> Service.pause(1500);          // 일은 1.5초 걸리는데 넘겨받는 한도는 1초
                var all = new ArrayList<Future<Service.Answer>>();
                for (int i = 1; i <= 5; i++) {
                    all.add(s.later("A", "U1", "k1", "B17")); Service.pause(1100);
                    say("%.1f초: 시도 %d, 승인 %d건", i * 1.1, LateWorker.attempt(s), s.approvals());
                }
                for (var f : all) f.get();
                say("손님이 그만 보낸 뒤: 시도 %d, 승인 %d건", LateWorker.attempt(s), s.approvals());
            }
        }
        System.out.println("[층마다 다시 부르기]");
        Amplify.run(3, 2, 4);
        System.exit(0);
    }
}
