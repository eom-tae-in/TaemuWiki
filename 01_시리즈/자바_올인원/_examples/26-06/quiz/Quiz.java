import java.lang.classfile.ClassFile;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** 26-06 퀴즈 2: 출력 예측 — 람다 클래스 · 숨은 클래스 · 메서드 핸들 조합. */
public class Quiz {
    public static void main(String[] args) throws Throwable {
        Runnable r = () -> { };
        Class<?> lc = r.getClass();
        System.out.println(lc.isHidden() + " " + lc.isSynthetic() + " " + lc.getName().startsWith("Quiz$$Lambda"));

        byte[] bytes = ClassFile.of().build(ClassDesc.of("Gen"), cb -> cb.withSuperclass(ConstantDescs.CD_Object));
        Class<?> hidden = MethodHandles.lookup().defineHiddenClass(bytes, true).lookupClass();
        boolean found;
        try {
            Class.forName(hidden.getName());
            found = true;
        } catch (ClassNotFoundException e) {
            found = false;
        }
        System.out.println(hidden.isHidden() + " " + hidden.getName().startsWith("Gen/") + " " + found);

        MethodHandle max = MethodHandles.lookup().findStatic(Math.class, "max", MethodType.methodType(int.class, int.class, int.class));
        MethodHandle atLeast10 = MethodHandles.insertArguments(max, 0, 10);
        MethodHandle plusOne = MethodHandles.lookup().findStatic(Math.class, "incrementExact", MethodType.methodType(int.class, int.class));
        MethodHandle both = MethodHandles.filterReturnValue(atLeast10, plusOne);
        System.out.println((int) atLeast10.invokeExact(3) + " " + (int) both.invokeExact(42) + " " + both.type());
    }
}
