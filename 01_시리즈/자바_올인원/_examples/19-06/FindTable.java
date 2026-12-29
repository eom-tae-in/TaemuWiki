import java.lang.invoke.*;
import java.lang.reflect.*;

import static java.lang.invoke.MethodType.methodType;

/** Lookup의 찾기 메서드를 하나씩: 무엇을 찾고, 나온 핸들의 타입이 어떻게 생겼는지 */
public class FindTable {
    static class Counter {
        static int made = 0;
        int count;
        Counter(int start) { count = start; made++; }
        int add(int n) { return count += n; }
        static String label(int n) { return "No." + n; }
        @Override public String toString() { return "Counter(" + count + ")"; }
    }
    static class Loud extends Counter {
        Loud(int s) { super(s); }
        @Override public String toString() { return super.toString() + "!!"; }
        static MethodHandle superToString() throws ReflectiveOperationException {
            return MethodHandles.lookup().findSpecial(Counter.class, "toString", methodType(String.class), Loud.class);
        }
    }

    static void row(String how, Object type, Object result) { System.out.printf("%-34s 타입 %-24s → %s%n", how, type, result); }

    public static void main(String[] args) throws Throwable {
        MethodHandles.Lookup l = MethodHandles.lookup();
        Class<Counter> C = Counter.class;

        MethodHandle ctor = l.findConstructor(C, methodType(void.class, int.class));       // 반환 타입은 void로 적는다
        Counter c = (Counter) ctor.invokeExact(10);
        row("findConstructor(int)", ctor.type(), c);

        MethodHandle add = l.findVirtual(C, "add", methodType(int.class, int.class));      // 받는 객체는 적지 않는다
        row("findVirtual(add)", add.type(), (int) add.invokeExact(c, 5));

        MethodHandle label = l.findStatic(C, "label", methodType(String.class, int.class));
        row("findStatic(label)", label.type(), (String) label.invokeExact(7));

        MethodHandle get = l.findGetter(C, "count", int.class), set = l.findSetter(C, "count", int.class);
        set.invokeExact(c, 100);
        row("findGetter(count)", get.type(), (int) get.invokeExact(c));
        row("findSetter(count)", set.type(), "100을 넣음");
        row("findStaticGetter(made)", l.findStaticGetter(C, "made", int.class).type(), (int) l.findStaticGetter(C, "made", int.class).invokeExact());

        Counter loud = new Loud(1);
        MethodHandle ts = l.findVirtual(Object.class, "toString", methodType(String.class));
        row("findVirtual(Object.toString)", ts.type(), (String) ts.invokeExact((Object) loud));
        row("findSpecial(Counter.toString)", Loud.superToString().type(), (String) Loud.superToString().invokeExact((Loud) loud));

        VarHandle vh = l.findVarHandle(C, "count", int.class), sv = l.findStaticVarHandle(C, "made", int.class);
        row("findVarHandle(count)", vh.coordinateTypes() + " " + vh.varType(), "CAS(100→1) " + vh.compareAndSet(c, 100, 1));
        row("findStaticVarHandle(made)", sv.coordinateTypes() + " " + sv.varType(), (int) sv.getAndAdd(1));
        VarHandle arr = MethodHandles.arrayElementVarHandle(int[].class);
        row("arrayElementVarHandle(int[])", arr.coordinateTypes() + " " + arr.varType(), (int) arr.get(new int[] {3, 4}, 1));

        Method m = C.getDeclaredMethod("add", int.class);
        row("unreflect(Method add)", l.unreflect(m).type(), (int) l.unreflect(m).invokeExact(c, 1));

        System.out.println("-- 틀리면 만들 때 바로 알려 준다");
        try { l.findVirtual(C, "label", methodType(String.class, int.class)); } catch (ReflectiveOperationException e) { System.out.println("static을 findVirtual로 → " + e); }
        try { l.findVirtual(C, "add", methodType(long.class, int.class)); } catch (ReflectiveOperationException e) { System.out.println("반환 타입을 long으로  → " + e); }
        try { l.findConstructor(C, methodType(C, int.class)); } catch (ReflectiveOperationException e) { System.out.println("생성자 반환을 Counter로 → " + e); }
    }
}
