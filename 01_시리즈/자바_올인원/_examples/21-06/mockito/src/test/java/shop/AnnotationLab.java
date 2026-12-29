package shop;

import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/** @Mock·@InjectMocks·@Captor를 진짜 Jupiter로 돌려 본다. 실행: mvn -q test-compile exec:exec -Dlab.main=shop.AnnotationLab */
public class AnnotationLab {
    static void run(String title, Class<?> test) {
        System.out.println(title);
        LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(selectClass(test)).build(), new TestExecutionListener() {
            @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                if (!id.isTest()) return;
                System.out.println("  " + id.getDisplayName() + " → " + r.getStatus());
                r.getThrowable().ifPresent(t -> System.out.println("      " + t.getClass().getSimpleName() + ": "
                        + String.valueOf(t.getMessage()).lines().map(String::strip).filter(l -> !l.isEmpty()).limit(2).reduce((a, b) -> a + " / " + b).orElse("")));
            }
        });
    }

    public static void main(String[] args) {
        run("⑫ @ExtendWith(MockitoExtension.class) + @Mock + @InjectMocks", AnnotationTests.OrderServiceTest.class);
        run("⑬ 확장을 빼먹음", AnnotationTests.NoExtension.class);
        run("⑭ 의존성은 셋인데 @Mock은 둘", AnnotationTests.MissingMock.class);
    }
}
