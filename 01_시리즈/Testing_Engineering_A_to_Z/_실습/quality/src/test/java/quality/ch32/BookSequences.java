package quality.ch32;

import net.jqwik.api.*;
import net.jqwik.api.state.*;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 승인, 반납, 재전송을 아무 순서로나 이어 붙여요. 단순한 모형과 답이 늘 같아야 해요. */
class BookSequences {
    // #region model
    /** 모형. 잊지 않는 가장 단순한 장부예요. */
    static class Model {
        final Map<String, String> answers = new HashMap<>();
        boolean held; int version = 7;
        String approve(String key) {
            if (answers.containsKey(key)) return answers.get(key);
            if (held) return "거절";
            held = true;
            answers.put(key, "승인 " + ++version);
            return answers.get(key);
        }
        String giveBack() {
            if (!held) return "거절";
            held = false;
            return "반납 " + ++version;
        }
    }
    record Both(ApprovalBook book, Model model) {}
    // #endregion

    static Both start() { return new Both(new ApprovalBook(Integer.getInteger("remember", 1_000_000)), new Model()); }

    // #region actions
    static Action<Both> approve() {
        Arbitrary<Integer> keys = Arbitraries.integers().between(1, 9);
        return (Action.Independent<Both>) () -> keys.map(k ->
                Transformer.mutate("k" + k + " 승인", s ->
                    assertEquals(s.model.approve("k" + k), s.book.approve("k" + k))));
    }
    static Action<Both> giveBack() {
        return (Action.Independent<Both>) () -> Arbitraries.just(
                Transformer.mutate("반납", s ->
                        assertEquals(s.model.giveBack(), s.book.giveBack())));
    }
    // #endregion

    // #region chain
    @Property void 어떤_순서로도_모형과_답이_같다(@ForAll("순서") ActionChain<Both> chain) {
        chain.run();
    }
    @Provide Arbitrary<ActionChain<Both>> 순서() {
        return ActionChain.startWith(BookSequences::start)
                .withAction(2, approve()).withAction(1, giveBack())
                .withMaxTransformations(40);
    }
    // #endregion
}
