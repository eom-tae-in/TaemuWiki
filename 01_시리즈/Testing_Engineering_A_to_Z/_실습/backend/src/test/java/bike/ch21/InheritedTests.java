package bike.ch21;

import bike.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;

/** 자식에 붙인 {@code @Transactional}이 물려받은 테스트에도 걸릴까요? */
class InheritedTests {
    // #region all
    @SpringBootTest @Import(MySqlConfig.class)
    static abstract class Parent {
        @Test void 부모에_있는_테스트() { System.out.println("  부모에 있는 테스트: " + state()); }
    }
    @Nested @Transactional class Child extends Parent {
        @Test void 자식에_있는_테스트() { System.out.println("  자식에 있는 테스트: " + state()); }
    }
    static String state() { return TestTransaction.isActive() ? "되돌림" : "트랜잭션 없음"; }
    // #endregion
}
