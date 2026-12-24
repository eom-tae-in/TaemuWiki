package ch45;

import bike.approval.*;
import bike.outbox.OutboxRelay;
import bike.view.SharedCache;

import static ch45.Street.*;
import static lab.Lab.*;

/** 연습문제 45: 캐시에 HELD가 있으면 원본에 묻지 않고 바로 거절하면 어떨까요? 무엇이 틀리고, 무엇은 안 틀리나요? */
public class FastNo {
    public static void main(String[] args) throws Exception {
        try (var st = new Street("rd45q")) {
            int port = st.server(); var cache = st.app(0).getBean(SharedCache.class); var relay = st.app(0).getBean(OutboxRelay.class); var rides = st.app(0).getBean(ApprovalService.class);
            approve(port, "A", "U1", "k1", "B17"); relay.once();                  // 원본 8:HELD, 캐시 8:HELD
            giveBack(port, "A", "B17", 8);                                        // 반납. 소식은 아직 안 갔어요
            var shown = cache.read("A", "B17");
            say("원본 %s, 캐시 %s:%s", st.source("A", "B17"), shown.version(), shown.state());
            say("캐시를 믿고 거절: %s   (빌릴 수 있는 자전거를 못 빌려요)", shown.state().equals("HELD") ? "409 BIKE_UNAVAILABLE" : "원본에 물어봄");
            say("원본에 물음:      %s", rides.answer(new ApprovalService.Command("A", "U2", "k2", "B17")));
            giveBack(port, "A", "B17", 10); relay.once();                         // 원본 11:AVAILABLE, 캐시도 11
            var a = rides.answer(new ApprovalService.Command("A", "U1", "k3", "B17"));
            shown = cache.read("A", "B17");
            say("반대로 원본 %s, 캐시 %s:%s", st.source("A", "B17"), shown.version(), shown.state());
            say("캐시를 믿고 원본에 물어도: %s   (둘이 빌리지는 못해요)", rides.answer(new ApprovalService.Command("A", "U2", "k4", "B17")));
            check(201, a.status(), "U1의 새 승인");
            say("U1이 옛 번호 k1을 다시 물으면: 캐시만 보면 409, 원본에 물으면 %s", rides.answer(new ApprovalService.Command("A", "U1", "k1", "B17")));
        }
    }
}
