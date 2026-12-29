package modutta;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.*;

/** 모듈끼리 정한 길로만 부르는지 봐요. DB 없이 클래스만 읽어요. */
class ModulesTest {
    // #region verify
    @Test void 경계를_지켜요() {
        var modules = ApplicationModules.of(ModuttaApplication.class);
        modules.verify();          // 속을 들여다보거나 서로 맞물려 부르면 실패해요
    }
    // #endregion
    @Test void 누가_누구를_부르나() {
        var modules = ApplicationModules.of(ModuttaApplication.class);
        modules.forEach(m -> { var to = m.getDirectDependencies(modules).uniqueModules().map(d -> d.getIdentifier().toString()).filter(n -> !n.equals("shared")).sorted().toList();
            if (!to.isEmpty()) System.out.println(m.getIdentifier() + " -> " + String.join(", ", to)); });
    }
}
