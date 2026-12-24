package moduta;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import java.util.concurrent.*;
import moduta.Service.*;

/** 어떤 구현이든 지켜야 하는 약속. 지시서의 T1~T12를 진짜 HTTP 요청과 DB의 최종 상태로 확인해요. */
class Contract {
    interface Case { void run(Service s) throws Exception; }
    static final Map<String, Case> CASES = new LinkedHashMap<>();
    static Answer get(Future<Answer> f) throws Exception { return f.get(15, TimeUnit.SECONDS); }

    static {
        CASES.put("T1 처음 승인", s -> {
            var r = s.post("A", "U1", "k1", "B17");
            assertThat(r.status()).isEqualTo(201);
            assertThat(s.bike("A", "B17")).isEqualTo("HELD·8"); assertThat(s.approvals()).isEqualTo(1);
            assertThat(s.bike("A", "B18")).isEqualTo("AVAILABLE·7"); assertThat(s.bike("B", "B17")).isEqualTo("AVAILABLE·7");
        });
        CASES.put("T2 응답을 잃고 다시 보냄", s -> {
            var first = s.post("A", "U1", "k1", "B17"); var again = s.post("A", "U1", "k1", "B17");
            assertThat(again.status()).isEqualTo(201); assertThat(again.id()).isEqualTo(first.id());
            assertThat(s.approvals()).isEqualTo(1); assertThat(s.bike("A", "B17")).isEqualTo("HELD·8");
        });
        CASES.put("T3 두 회원이 한 자전거를 다툼", s -> {
            Service.Hooks.beforeAttempt = Service.together(2);
            var a = s.later("A", "U1", "k1", "B17"); var b = s.later("A", "U2", "k2", "B17");
            assertThat(List.of(get(a).status(), get(b).status())).containsExactlyInAnyOrder(201, 409);
            assertThat(List.of(get(a).code(), get(b).code())).contains("BIKE_UNAVAILABLE");
            assertThat(s.approvals()).isEqualTo(1); assertThat(s.bike("A", "B17")).isEqualTo("HELD·8");
        });
        CASES.put("T4 같은 키에 다른 자전거", s -> {
            s.post("A", "U1", "k1", "B17"); var r = s.post("A", "U1", "k1", "B18");
            assertThat(r.status()).isEqualTo(409); assertThat(r.code()).isEqualTo("KEY_REUSED");
            assertThat(s.bike("A", "B18")).isEqualTo("AVAILABLE·7");
        });
        CASES.put("T5 권한 없는 지역", s -> {
            var r = s.post("B", "U1", "k1", "B17");
            assertThat(r.status()).isEqualTo(403); assertThat(r.body().size()).isEqualTo(1);     // 코드 말고는 알려 주지 않아요
            assertThat(s.bike("B", "B17")).isEqualTo("AVAILABLE·7"); assertThat(s.approvals()).isZero();
        });
        CASES.put("T6 커밋 전에 실패한 뒤 다시 보냄", s -> {
            Service.Hooks.failBeforeCommit = true;
            assertThat(s.post("A", "U1", "k1", "B17").status()).isEqualTo(500);
            assertThat(Service.Hooks.insideBeforeFail).isEqualTo("HELD·8, 승인 1건");              // 실패하기 전에는 두 변경이 있었어요
            assertThat(s.bike("A", "B17")).isEqualTo("AVAILABLE·7"); assertThat(s.approvals()).isZero();
            Service.Hooks.failBeforeCommit = false;
            assertThat(s.post("A", "U1", "k1", "B17").status()).isEqualTo(201); assertThat(s.approvals()).isEqualTo(1);
        });
        CASES.put("T7 같은 요청 둘이 겹침", s -> {
            Service.Hooks.beforeAttempt = s.sameKeyTogether();
            var a = s.later("A", "U1", "k1", "B17"); var b = s.later("A", "U1", "k1", "B17");
            assertThat(List.of(get(a).status(), get(b).status())).containsExactly(201, 201);
            assertThat(get(a).id()).isEqualTo(get(b).id());
            assertThat(s.approvals()).isEqualTo(1); assertThat(s.bike("A", "B17")).isEqualTo("HELD·8");
        });
        CASES.put("T8 같은 키로 두 자전거를 동시에", s -> {
            Service.Hooks.beforeAttempt = s.sameKeyTogether();
            var a = s.later("A", "U1", "k1", "B17"); var b = s.later("A", "U1", "k1", "B18");
            assertThat(List.of(get(a).status(), get(b).status())).containsExactlyInAnyOrder(201, 409);
            assertThat(List.of(get(a).code(), get(b).code())).contains("KEY_REUSED");
            assertThat(List.of(s.bike("A", "B17"), s.bike("A", "B18"))).containsExactlyInAnyOrder("HELD·8", "AVAILABLE·7");
            assertThat(s.approvals()).isEqualTo(1);
        });
        CASES.put("T9 두 회원이 우연히 같은 키", s -> {
            Service.Hooks.beforeAttempt = Service.together(2);
            var a = s.later("A", "U1", "k1", "B17"); var b = s.later("A", "U2", "k1", "B18");
            assertThat(List.of(get(a).status(), get(b).status())).containsExactly(201, 201);
            assertThat(s.approvals()).isEqualTo(2); assertThat(s.bike("B", "B17")).isEqualTo("AVAILABLE·7");
        });
        CASES.put("T10 7을 읽고 늦게 돌아온 작업", s -> {
            var read = new CountDownLatch(1); var resume = new CountDownLatch(1);
            Service.Hooks.beforeAttempt = c -> {
                if (!c.key().equals("late")) return;
                read.countDown(); try { resume.await(10, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); }
            };
            var late = s.later("A", "U2", "late", "B17");
            assertThat(read.await(5, TimeUnit.SECONDS)).isTrue();                                 // 7을 읽고 멈췄어요
            s.post("A", "U1", "k1", "B17");                                                      // 8
            assertThat(s.app.getBean(Returns.class).release("A", "U1", "B17", 8)).isTrue();      // 9
            resume.countDown();
            assertThat(get(late).status()).isEqualTo(409); assertThat(get(late).code()).isEqualTo("BIKE_CHANGED");
            assertThat(s.bike("A", "B17")).isEqualTo("AVAILABLE·9"); assertThat(s.approvals()).isEqualTo(1);
            assertThat(s.post("A", "U2", "new", "B17").body().path("heldVersion").asInt()).isEqualTo(10);   // 새 명령은 돼요
        });
        CASES.put("T11 반납과 재대여 뒤의 재전송", s -> {
            var first = s.post("A", "U1", "k1", "B17");
            var returns = s.app.getBean(Returns.class);
            assertThat(returns.release("A", "U1", "B17", 8)).isTrue();
            assertThat(s.post("A", "U2", "k2", "B17").body().path("heldVersion").asInt()).isEqualTo(10);
            var again = s.post("A", "U1", "k1", "B17");
            assertThat(again.id()).isEqualTo(first.id()); assertThat(again.body().path("heldVersion").asInt()).isEqualTo(8);
            assertThat(returns.release("A", "U1", "B17", 8)).isFalse();                          // 늦은 반납은 새 대여를 못 풀어요
            assertThat(s.bike("A", "B17")).isEqualTo("HELD·10"); assertThat(s.approvals()).isEqualTo(2);
        });
        CASES.put("T12 커밋된 뒤 확인을 잃음", s -> lostAck(s, Cable.Cut.AFTER_COMMIT, 1));
        CASES.put("T12 커밋되기 전에 끊김", s -> lostAck(s, Cable.Cut.BEFORE_COMMIT, 0));
    }

    /** 앱이 COMMIT의 답을 못 받게 진짜 연결을 끊어요. 앱이 받은 오류만으로는 두 경우를 구분할 수 없어요. */
    private static void lostAck(Service s, Cable.Cut when, int reallyCommitted) throws Exception {
        Service.Hooks.beforeAttempt = c -> { s.cable.cutNext(when); Service.Hooks.beforeAttempt = x -> { }; };
        var answer = s.later("A", "U1", "k1", "B17");
        assertThat(s.cable.wasCut()).as("정말 COMMIT에서 끊겼나요").isTrue();
        assertThat(s.approvals()).as("끊긴 순간 DB의 진실").isEqualTo(reallyCommitted);
        var first = get(answer);
        // 확정된 거절로 답하면 안 돼요. 곧바로 확인해서 201이거나, "모른다"거나, "처리 중"이에요
        assertThat(first.status() == 201 || List.of("OUTCOME_UNKNOWN", "IN_PROGRESS").contains(first.code())).as("첫 응답 " + first).isTrue();
        Answer again; long limit = System.nanoTime() + 10_000_000_000L;                          // 손님은 같은 키로만 다시 물어요
        do { again = s.post("A", "U1", "k1", "B17"); } while (again.status() != 201 && System.nanoTime() < limit);
        assertThat(again.status()).isEqualTo(201); if (first.status() == 201) assertThat(again.id()).isEqualTo(first.id());
        assertThat(s.approvals()).isEqualTo(1); assertThat(s.bike("A", "B17")).isEqualTo("HELD·8");
    }
}
