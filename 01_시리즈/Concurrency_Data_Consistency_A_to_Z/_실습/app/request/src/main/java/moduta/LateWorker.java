package moduta;

import static moduta.Each.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 첫 시도가 오래 멈춰서 둘째 시도가 넘겨받았어요. 그 뒤에 첫 시도가 깨어나요. */
class LateWorker {
    public static void main(String[] args) throws Exception {
        Each.db(s -> {
            for (boolean changed : new boolean[]{false, true}) {
                s.reset();
                var stopped = new CountDownLatch(1); var wake = new CountDownLatch(1); var calls = new AtomicInteger();
                java.util.function.Consumer<Approve> pauseFirst = c -> { if (calls.incrementAndGet() == 1) { stopped.countDown(); LateCommit.await(wake); } };
                if (changed) Service.Hooks.beforeCommit = pauseFirst; else Service.Hooks.beforeAttempt = pauseFirst;
                say(changed ? "자전거와 승인을 바꾸고, 커밋 전에 멈춤" : "아무것도 바꾸기 전에 멈춤");
                var first = s.later("A", "U1", "k1", "B17"); LateCommit.await(stopped);
                Service.pause(1200);                                  // 처리 중인 채 1초 한도를 넘겼어요
                var second = s.later("A", "U1", "k1", "B17"); Service.pause(500);
                say("  둘째가 넘겨받은 뒤: 시도 %d, %s", attempt(s), second.isDone() ? "끝남" : "첫째의 행 잠금을 기다림");
                wake.countDown();
                var a = first.get(10, TimeUnit.SECONDS); var b = second.get(10, TimeUnit.SECONDS);
                say("  둘 다 끝난 뒤     : 시도 %d, 두 응답이 %s, 승인 %d건, 자전거 %s", attempt(s), a.id().equals(b.id()) ? "같은 승인" : "다른 승인", s.approvals(), s.bike("A", "B17"));
                must(a.status() == 201 && a.id().equals(b.id()) && s.approvals() == 1, a + " / " + b);
            }
        }, "--moduta.flow=reserve", "--moduta.lease-seconds=1");
    }
    static int attempt(Service s) { return s.jdbc.sql("SELECT attempt_no FROM command_record").query(Integer.class).single(); }
}
