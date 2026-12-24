package bike.answers;

import org.junit.jupiter.api.*;
import org.junit.platform.launcher.core.*;
import org.junit.platform.launcher.listeners.SummaryGeneratingListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/** 연습문제 16. 도서관 앱의 테스트 일곱 개가 컨텍스트를 몇 번 만드는지 세요. */
class LibraryContexts {
    interface Mail { void send(String to); }
    @Configuration static class App { @Bean Mail mail() { return to -> {}; } }

    @SpringJUnitConfig(App.class) static abstract class Base {
        static final List<String> made = new ArrayList<>();
        static final Set<ApplicationContext> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        @Autowired ApplicationContext context;
        @Test void t() { System.out.println("  " + getClass().getSimpleName() + ": " + (seen.add(context) ? "새로 켬" : "다시 씀")); }
    }
    static class LoanTest extends Base { @MockitoBean Mail mail; }
    static class ReturnTest extends Base { @MockitoBean Mail mail; }
    static class FineTest extends Base { @MockitoBean Mail sender; }
    static class SearchTest extends Base { }
    @TestPropertySource(properties = "loan.days=3") static class LateTest extends Base { @MockitoBean Mail mail; }
    @DirtiesContext static class CleanTest extends Base { @MockitoBean Mail mail; }
    static class OverdueTest extends Base { @MockitoBean Mail mail; }

    static abstract class WithMail extends Base { @MockitoBean Mail mail; }
    static class Loan2 extends WithMail { } static class Return2 extends WithMail { } static class Fine2 extends WithMail { }
    static class Search2 extends WithMail { } static class Clean2 extends WithMail { } static class Overdue2 extends WithMail { }

    public static void main(String[] args) {
        run("고치기 전", LoanTest.class, ReturnTest.class, FineTest.class, SearchTest.class, LateTest.class, CleanTest.class, OverdueTest.class);
        run("고친 뒤", Loan2.class, Return2.class, Fine2.class, Search2.class, Clean2.class, Overdue2.class);
    }
    static void run(String name, Class<?>... classes) {
        Base.seen.clear();
        for (Class<?> c : classes) {
            var result = new SummaryGeneratingListener();
            LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(selectClass(c)).build(), result);
            if (result.getSummary().getTestsFailedCount() > 0) throw new IllegalStateException(result.getSummary().getFailures().getFirst().getException());
        }
        System.out.println(name + ": 켠 횟수 " + Base.seen.size());
    }
}
