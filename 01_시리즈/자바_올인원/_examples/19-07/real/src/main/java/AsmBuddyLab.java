import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import net.bytebuddy.ByteBuddy;
import net.bytebuddy.ClassFileVersion;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.implementation.bind.annotation.Origin;
import net.bytebuddy.implementation.bind.annotation.RuntimeType;
import net.bytebuddy.implementation.bind.annotation.SuperCall;
import net.bytebuddy.matcher.ElementMatchers;
import net.bytebuddy.utility.OpenedClassReader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** 19-07 ⑥~⑧ 본편과 같은 일을 진짜 ASM 9.11.1과 ByteBuddy 1.18.17로: mvn -q compile exec:exec */
public class AsmBuddyLab {
    /** 대상: 본편의 Shop과 같은 모양 */
    public static class Shop {
        public int order(String item, int qty) { int total = price(item) * qty; System.out.println("     주문 " + item + " × " + qty + " = " + total + "원"); return total; }
        int price(String item) { return item.length() * 6_000; }
    }
    /** ⑥이 끼워 넣을 메서드 */
    public static class Trace { public static void enter(String m) { System.out.println("     → " + m); } }
    /** ⑦ 하위 클래스 방식이 부를 가로채기 메서드 */
    public static class Interceptor {
        @RuntimeType public static Object around(@Origin Method m, @SuperCall Callable<?> original) throws Exception {
            System.out.println("     가로챔: " + m.getName() + " 전"); Object r = original.call(); System.out.println("     가로챔: " + m.getName() + " 후, 결과 " + r); return r;
        }
    }
    /** ⑦ 본문에 직접 끼워 넣는 방식(Advice). 이 코드가 대상 메서드 안으로 복사돼요 */
    public static class Timing {
        @Advice.OnMethodEnter static long enter() { return 1; }
        @Advice.OnMethodExit static void exit(@Advice.Origin("#m") String m, @Advice.Enter long one) { System.out.println("     끼워 넣음: " + m + " 끝"); }
    }

    static byte[] bytesOf(Class<?> c) throws Exception { try (InputStream in = c.getResourceAsStream("/" + c.getName().replace('.', '/') + ".class")) { return in.readAllBytes(); } }
    /** 고친 Shop만 직접 정의하고 나머지는 부모에게 맡기는 로더 */
    static class Loader extends ClassLoader {
        final byte[] b; Loader(byte[] b) { super(AsmBuddyLab.class.getClassLoader()); this.b = b; }
        @Override protected Class<?> loadClass(String n, boolean r) throws ClassNotFoundException {
            if (!n.equals(Shop.class.getName())) return super.loadClass(n, r);
            Class<?> c = findLoadedClass(n); return c != null ? c : defineClass(n, b, 0, b.length);
        }
    }

    public static void main(String[] args) throws Exception {
        byte[] shop = bytesOf(Shop.class);
        System.out.println("⑥ ASM — 모든 메서드의 시작에 Trace.enter(이름) 끼워 넣기");
        byte[] changed = asm(shop);
        Object o = new Loader(changed).loadClass(Shop.class.getName()).getConstructor().newInstance();
        o.getClass().getMethod("order", String.class, int.class).invoke(o, "책", 2);
        System.out.println("   바이트 " + shop.length + " → " + changed.length + ", ClassFile API의 verify 오류 " + ClassFile.of().verify(changed).size() + "개");
        System.out.println("   읽기만: 메서드와 부르는 곳 → " + calls(shop));

        System.out.println("\n⑦ ByteBuddy — 같은 일을 선언으로");
        Class<? extends Shop> sub = new ByteBuddy().subclass(Shop.class).method(ElementMatchers.named("order")).intercept(MethodDelegation.to(Interceptor.class))
                .make().load(Shop.class.getClassLoader()).getLoaded();
        System.out.println("   하위 클래스로 가로채기 → " + sub.getSimpleName().replaceAll("\\$[A-Za-z0-9]{8}$", "\\$…") + " (부모 " + sub.getSuperclass().getSimpleName() + ")");
        sub.getConstructor().newInstance().order("펜", 3);
        byte[] adv = new ByteBuddy().redefine(Shop.class).visit(Advice.to(Timing.class).on(ElementMatchers.named("order").or(ElementMatchers.named("price")))).make().getBytes();
        System.out.println("   본문에 끼워 넣기(Advice) → 하위 클래스 없이 Shop 자체를 고침, " + shop.length + " → " + adv.length + "바이트");
        Object p = new Loader(adv).loadClass(Shop.class.getName()).getConstructor().newInstance();
        p.getClass().getMethod("order", String.class, int.class).invoke(p, "컵", 1);

        System.out.println("\n⑧ 새 버전의 클래스 파일을 만나면 — 버전 숫자만 바꿔서 확인");
        System.out.println("   이 JDK의 클래스 파일 " + ClassFile.latestMajorVersion() + " (" + ClassFileVersion.ofThisVm() + ")");
        for (int major : new int[] {69, 70, 72, 73}) {
            byte[] v = shop.clone(); v[6] = (byte) (major >> 8); v[7] = (byte) major;
            System.out.println("   버전 " + major + "(JDK " + (major - 44) + ")\n      ASM           " + attempt(() -> { new ClassReader(v); return "읽음"; }) + "\n      ByteBuddy     " + attempt(() -> { OpenedClassReader.of(v); return "읽음"; }) + "\n      ClassFile API " + attempt(() -> { ClassFile.of().parse(v); return "읽음"; }));
        }
    }

    static byte[] asm(byte[] bytes) {
        ClassReader cr = new ClassReader(bytes);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                MethodVisitor mv = super.visitMethod(acc, name, desc, sig, ex);
                if (name.equals("<init>")) return mv;
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override public void visitCode() {
                        super.visitCode();
                        visitLdcInsn(name);
                        visitMethodInsn(Opcodes.INVOKESTATIC, "AsmBuddyLab$Trace", "enter", "(Ljava/lang/String;)V", false);
                    }
                };
            }
        }, 0);
        return cw.toByteArray();
    }

    static List<String> calls(byte[] bytes) {
        List<String> out = new ArrayList<>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override public MethodVisitor visitMethod(int acc, String name, String desc, String sig, String[] ex) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override public void visitMethodInsn(int op, String owner, String m, String d, boolean itf) { if (!name.equals("<init>")) out.add(name + "→" + owner.substring(owner.lastIndexOf('/') + 1) + "." + m); }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return out;
    }

    static String attempt(Callable<String> c) { try { return c.call(); } catch (Throwable e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); } }
}
