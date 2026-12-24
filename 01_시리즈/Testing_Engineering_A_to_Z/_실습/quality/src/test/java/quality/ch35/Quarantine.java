package quality.ch35;

import org.junit.jupiter.api.extension.*;

import java.lang.annotation.*;
import java.time.LocalDate;

import static org.junit.jupiter.api.extension.ConditionEvaluationResult.*;

/** 가끔 실패하는 테스트를 잠깐 빼 둬요. 누가 언제까지 고칠지 적어야 하고, 기한이 지나면 다시 돌아요. */
// #region quarantine
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
@ExtendWith(Quarantine.Rule.class)
public @interface Quarantine {
    String owner();
    String until();
    String evidence();

    class Rule implements ExecutionCondition {
        @Override public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext c) {
            var q = c.getElement().map(e -> e.getAnnotation(Quarantine.class)).orElse(null);
            if (q == null) return enabled("격리 안 함");
            boolean due = today().isAfter(LocalDate.parse(q.until()));
            String who = q.owner() + ", " + q.until() + "까지, " + q.evidence();
            return due ? enabled("격리 기한이 지남: " + who) : disabled("격리: " + who);
        }
        // #endregion
        static LocalDate today() { return LocalDate.parse(System.getProperty("today", LocalDate.now().toString())); }
    }
}
