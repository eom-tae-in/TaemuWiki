import java.lang.instrument.*;
import java.security.ProtectionDomain;
import java.util.*;

public class Quiz {
    static final List<String> seen = Collections.synchronizedList(new ArrayList<>());

    public static void premain(String args, Instrumentation inst) {
        System.out.println("premain " + args + " " + (inst.getAllLoadedClasses().length > 0));
        inst.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(Module m, ClassLoader l, String name, Class<?> c, ProtectionDomain pd, byte[] b) {
                if (name != null && name.startsWith("Quiz")) seen.add(name);
                return null;
            }
        });
    }

    static class Late { static String hi() { return "late"; } }

    public static void main(String[] args) {
        System.out.println("main " + seen);
        System.out.println(Late.hi() + " " + seen);
    }
}
