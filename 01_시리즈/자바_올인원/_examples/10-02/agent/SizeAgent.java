import java.lang.instrument.Instrumentation;

/** -javaagent로 붙어서 Instrumentation(객체 크기 측정)을 넘겨주는 작은 에이전트 */
public class SizeAgent {
    static volatile Instrumentation inst;
    public static void premain(String args, Instrumentation i) { inst = i; }
    public static long sizeOf(Object o) { return inst.getObjectSize(o); }
}
