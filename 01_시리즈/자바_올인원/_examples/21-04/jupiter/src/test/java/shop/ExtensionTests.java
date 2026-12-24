package shop;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.*;

import java.time.*;

class ExtensionTests {
    /** 감싸는 순서를 보려고 이름을 찍는 확장. 시작 시각은 필드가 아니라 Store에 둔다. */
    static class Timing implements BeforeEachCallback, AfterEachCallback {
        static final ExtensionContext.Namespace NS = ExtensionContext.Namespace.create(Timing.class);
        @Override public void beforeEach(ExtensionContext ctx) {
            LifecycleTests.log("Timing.beforeEach"); ctx.getStore(NS).put("start", System.nanoTime());
        }
        @Override public void afterEach(ExtensionContext ctx) {
            long start = ctx.getStore(NS).remove("start", long.class);
            LifecycleTests.log("Timing.afterEach — " + ctx.getDisplayName() + " 시간 잼: " + (System.nanoTime() - start > 0));
        }
    }
    static class Audit implements BeforeEachCallback, AfterEachCallback {
        @Override public void beforeEach(ExtensionContext ctx) { LifecycleTests.log("  Audit.beforeEach"); }
        @Override public void afterEach(ExtensionContext ctx) { LifecycleTests.log("  Audit.afterEach"); }
    }
    static class ClockResolver implements ParameterResolver {
        @Override public boolean supportsParameter(ParameterContext p, ExtensionContext e) { return p.getParameter().getType() == Clock.class; }
        @Override public Object resolveParameter(ParameterContext p, ExtensionContext e) { return PriceCalculatorTest.at("2026-10-31"); }
    }

    @ExtendWith({ Timing.class, Audit.class, ClockResolver.class })
    static class OrderTest {
        @BeforeEach void setUp() { LifecycleTests.log("    @BeforeEach"); }
        @Test void 주말_주문(Clock clock) { LifecycleTests.log("      테스트: " + LocalDate.now(clock).getDayOfWeek()); }
        @AfterEach void tearDown() { LifecycleTests.log("    @AfterEach"); }
    }
    /** 아무도 채워 줄 수 없는 매개변수 */
    @ExtendWith(ClockResolver.class)
    static class NoResolver { @Test void 모르는_타입(java.util.Random r) { } }
}
