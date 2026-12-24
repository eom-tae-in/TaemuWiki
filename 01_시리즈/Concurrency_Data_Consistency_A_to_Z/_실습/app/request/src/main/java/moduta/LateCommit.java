package moduta;

import static moduta.Each.*;

import java.time.Duration;
import java.util.concurrent.*;

/** 첫 요청이 아직 커밋하지 않았을 때 결과를 물으면 "없음"이에요. 그 뒤에 커밋돼요. */
class LateCommit {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            for (String next : new String[]{"새 키", "같은 키"}) {
                s.reset();
                var working = new CountDownLatch(1); var goOn = new CountDownLatch(1);
                Service.Hooks.beforeCommit = c -> { if (working.getCount() == 0) return; working.countDown(); await(goOn); };
                var lost = s.clients.submit(() -> s.post("A", "U1", "k1", "B17", Duration.ofMillis(500)));
                await(working);                                     // 두 변경을 마치고 커밋 직전에 멈췄어요
                say("k1의 첫 요청: %s", lost.get());
                say("k1의 결과 조회: %s", s.find("A", "U1", "k1"));
                Future<Service.Answer> again = next.equals("새 키") ? s.later("A", "U1", "k2", "B17") : s.later("A", "U1", "k1", "B17");
                Service.pause(300); must(!again.isDone(), "첫 요청의 잠금을 기다려야 해요");
                goOn.countDown();                                   // 첫 요청이 이제 커밋돼요
                say("  %s로 다시 보내니: %s", next, again.get(10, TimeUnit.SECONDS));
                say("  k1의 결과 조회: %s, 자전거 %s", s.find("A", "U1", "k1"), s.bike("A", "B17"));
            }
        });
    }
    static void await(CountDownLatch l) {
        try { must(l.await(10, TimeUnit.SECONDS), "시간 초과"); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
}
