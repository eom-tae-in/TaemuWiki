package mini;

import org.junit.platform.engine.*;
import org.junit.platform.engine.discovery.ClassSelector;
import org.junit.platform.engine.support.descriptor.*;

import java.lang.reflect.*;
import java.util.*;

/**
 * 아주 작은 테스트 엔진. JUnit 플랫폼은 엔진에게 "찾아 줘(discover)"와 "실행해 줘(execute)" 두 가지만 부탁해요.
 * Jupiter·Vintage·Cucumber·Spock 엔진도 결국 이 두 메서드를 구현한 것이에요.
 */
public class MiniEngine implements TestEngine {
    @Override public String getId() { return "mini"; }

    // ── 찾기: 선택된 클래스에서 @MiniTest 메서드를 찾아 나무(TestDescriptor)로 ──────────
    @Override public TestDescriptor discover(EngineDiscoveryRequest request, UniqueId engineId) {
        EngineDescriptor engine = new EngineDescriptor(engineId, "미니 엔진");
        for (ClassSelector sel : request.getSelectorsByType(ClassSelector.class)) {
            Class<?> c = sel.getJavaClass();
            List<Method> tests = Arrays.stream(c.getDeclaredMethods()).filter(m -> m.isAnnotationPresent(MiniTest.class))
                    .sorted(Comparator.comparing(Method::getName)).toList();
            if (tests.isEmpty()) continue;
            ClassNode cn = new ClassNode(engineId.append("class", c.getName()), c);
            engine.addChild(cn);
            for (Method m : tests) {
                MethodNode mn = new MethodNode(cn.getUniqueId().append("method", m.getName()), m, null);
                cn.addChild(mn);
                MiniValues vs = m.getAnnotation(MiniValues.class);
                if (vs != null) for (int v : vs.value()) mn.addChild(new MethodNode(mn.getUniqueId().append("value", String.valueOf(v)), m, v));
            }
        }
        return engine;
    }

    // ── 실행: 나무를 내려가며 시작/끝을 플랫폼에 알림 ──────────────────────────────
    @Override public void execute(ExecutionRequest request) {
        run(request.getRootTestDescriptor(), request.getEngineExecutionListener());
    }

    private void run(TestDescriptor d, EngineExecutionListener listener) {
        listener.executionStarted(d);
        TestExecutionResult result = TestExecutionResult.successful();
        if (d instanceof MethodNode mn && mn.leaf()) {
            try { mn.invoke(); }
            catch (InvocationTargetException e) { result = TestExecutionResult.failed(e.getCause()); }
            catch (Exception e) { result = TestExecutionResult.failed(e); }
        } else {
            for (TestDescriptor child : d.getChildren()) run(child, listener);
        }
        listener.executionFinished(d, result);
    }

    static final class ClassNode extends AbstractTestDescriptor {
        ClassNode(UniqueId id, Class<?> c) { super(id, c.getSimpleName(), ClassSource.from(c)); }
        @Override public Type getType() { return Type.CONTAINER; }
    }

    static final class MethodNode extends AbstractTestDescriptor {
        final Method method; final Integer value;
        MethodNode(UniqueId id, Method m, Integer value) {
            super(id, value == null ? m.getName() + "()" : "[" + value + "]", MethodSource.from(m));
            this.method = m; this.value = value;
        }
        boolean leaf() { return getChildren().isEmpty() && (value != null || method.getParameterCount() == 0); }
        @Override public Type getType() { return leaf() ? Type.TEST : Type.CONTAINER; }

        void invoke() throws Exception {
            Class<?> c = method.getDeclaringClass();
            Object instance = c.getDeclaredConstructor().newInstance();                 // 테스트마다 새 인스턴스
            for (Method m : c.getDeclaredMethods()) if (m.isAnnotationPresent(MiniBeforeEach.class)) { m.setAccessible(true); m.invoke(instance); }
            method.setAccessible(true);
            if (value == null) method.invoke(instance); else method.invoke(instance, value);
        }
    }
}
