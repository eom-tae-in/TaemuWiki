package cafe;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModuleTest {
    /** 다른 모듈의 속(하위 패키지)을 들여다보거나, 서로 돌고 돌면 실패해요. */
    @Test
    void 모듈의_경계를_지킨다() {
        ApplicationModules.of(CafeApplication.class).verify();
    }
}
