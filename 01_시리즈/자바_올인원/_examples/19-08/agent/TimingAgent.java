package agent;

import java.lang.classfile.*;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.*;
import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;
import java.util.concurrent.atomic.*;

import static java.lang.constant.ConstantDescs.*;

/**
 * 19-08 자바 에이전트 — 대상 클래스의 모든 메서드에 시간 재기를 끼워 넣어요(ClassFile API).
 *   정적:  java -javaagent:timing-agent.jar=app.Shop ...      → premain
 *   동적:  VirtualMachine.attach(pid).loadAgent(jar, "app.Shop") → agentmain (+ 이미 올라온 클래스 다시 변환)
 */
public final class TimingAgent {
    static final AtomicInteger SEEN = new AtomicInteger();          // 변환기를 지나간 클래스 수
    static final AtomicLong TRANSFORM_NS = new AtomicLong();

    public static void premain(String args, Instrumentation inst) {
        System.out.println("[agent] premain(" + args + ") · 재변환 지원 " + inst.isRetransformClassesSupported()
                + " · 이미 올라온 클래스 " + inst.getAllLoadedClasses().length + "개");
        inst.addTransformer(new Timer(args), false);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> System.out.printf("[agent] 변환기를 지나간 클래스 %d개 · 변환기 안에서 쓴 시간 %.1f ms%n",
                SEEN.get(), TRANSFORM_NS.get() / 1e6)));
    }

    public static void agentmain(String args, Instrumentation inst) throws Exception {
        System.out.println("[agent] agentmain(" + args + ") · 재변환 지원 " + inst.isRetransformClassesSupported());
        Class<?> target = Arrays.stream(inst.getAllLoadedClasses()).filter(c -> c.getName().equals(args)).findFirst().orElseThrow();
        System.out.println("[agent] 이미 올라온 " + target.getName() + " 수정 가능? " + inst.isModifiableClass(target));
        Timer t = new Timer(args);
        inst.addTransformer(t, true);
        inst.retransformClasses(target);                          // 이미 올라온 클래스의 메서드 몸통 바꾸기
        System.out.println("[agent] retransformClasses(" + target.getSimpleName() + ") 완료");

        ClassFileTransformer addMethod = new ClassFileTransformer() {     // 메서드를 하나 '추가'하려는 변환
            @Override public byte[] transform(Module m, ClassLoader l, String name, Class<?> cls, ProtectionDomain pd, byte[] bytes) {
                if (!name.equals(args.replace('.', '/'))) return null;
                ClassFile cf = ClassFile.of();
                return cf.transformClass(cf.parse(bytes), ClassTransform.endHandler(cb ->
                        cb.withMethodBody("extra", MethodTypeDesc.of(CD_void), ClassFile.ACC_PUBLIC, b -> b.return_())));
            }
        };
        inst.addTransformer(addMethod, true);
        try { inst.retransformClasses(target); System.out.println("[agent] 메서드 추가 재변환 성공?!"); }
        catch (Throwable e) { System.out.println("[agent] 메서드 추가 재변환 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        finally { inst.removeTransformer(addMethod); }

        Object sample = target.getDeclaredConstructor().newInstance();
        System.out.println("[agent] getObjectSize: new Object() " + inst.getObjectSize(new Object()) + " · new int[10] " + inst.getObjectSize(new int[10])
                + " · \"hello\" " + inst.getObjectSize("hello") + " · " + target.getSimpleName() + " " + inst.getObjectSize(sample) + "바이트(얕은 크기)");
    }

    /** className(점 표기)의 모든 메서드 앞뒤에 Timing.enter/exit을 끼워 넣는 변환기 */
    static final class Timer implements ClassFileTransformer {
        final String internal;
        Timer(String className) { this.internal = className.replace('.', '/'); }
        @Override public byte[] transform(Module module, ClassLoader loader, String name, Class<?> redefining, ProtectionDomain pd, byte[] bytes) {
            long t0 = System.nanoTime();
            try {
                SEEN.incrementAndGet();
                if (!internal.equals(name)) return null;            // null = 손대지 않음
                ClassFile cf = ClassFile.of();
                ClassModel cm = cf.parse(bytes);
                byte[] out = cf.transformClass(cm, (cb, ce) -> {
                    if (ce instanceof MethodModel mm && mm.code().isPresent() && !mm.methodName().equalsString("<init>")) {
                        String label = name.replace('/', '.') + "." + mm.methodName().stringValue();
                        cb.transformMethod(mm, MethodTransform.transformingCode(new CodeTransform() {
                            @Override public void atStart(CodeBuilder b) { b.ldc(label).invokestatic(ClassDesc.of("agent.Timing"), "enter", MethodTypeDesc.of(CD_void, CD_String)); }
                            @Override public void accept(CodeBuilder b, CodeElement e) {
                                if (e instanceof ReturnInstruction) b.ldc(label).invokestatic(ClassDesc.of("agent.Timing"), "exit", MethodTypeDesc.of(CD_void, CD_String));
                                b.with(e);
                            }
                        }));
                    } else cb.with(ce);
                });
                System.out.println("[agent] 변환 " + name + (redefining != null ? " (재변환)" : " (처음 로드)") + " · " + bytes.length + " → " + out.length + "바이트");
                return out;
            } catch (Throwable e) {                                 // 변환기의 예외는 조용히 삼켜져요 → 직접 찍기
                System.out.println("[agent] 변환 실패 " + name + ": " + e);
                return null;
            } finally { TRANSFORM_NS.addAndGet(System.nanoTime() - t0); }
        }
    }
}
