import java.io.*;
import java.lang.classfile.*;
import java.lang.classfile.instruction.*;
import java.lang.constant.*;
import java.lang.invoke.*;
import java.lang.reflect.*;
import java.util.*;

import static java.lang.constant.ConstantDescs.*;

/**
 * 19-07 바이트코드 조작 — JDK 24 ClassFile API(java.lang.classfile)로
 *   ① 읽기: 이미 컴파일된 클래스에서 금지 API 호출 찾기
 *   ② 고치기: 모든 메서드에 시간 재기 삽입 + System.out.println을 다른 메서드로 바꿔치기
 *   ③ 만들기: 필드 접근기를 숨은 클래스(NESTMATE)로 생성 → private 필드 읽기, 비용 비교
 *   ④ 검증: 스택 맵 없는 분기 → VerifyError, 스택이 모자라는 코드 → 만들 때 거부
 *   ⑤ 버전: 미래 버전 클래스 파일을 읽으면?
 *   javac -d out BytecodeLab.java && java -Dstdout.encoding=UTF-8 -cp out BytecodeLab
 */
public class BytecodeLab {
    static final ClassFile CF = ClassFile.of();

    public static void main(String[] a) throws Throwable {
        byte[] shop = bytesOf(Shop.class);
        read(shop);
        transform(shop);
        generate();
        verify();
        version(shop);
    }

    static byte[] bytesOf(Class<?> c) throws IOException {
        try (InputStream in = c.getResourceAsStream(c.getSimpleName() + ".class")) { return in.readAllBytes(); }
    }

    // ── ① 읽기 ─────────────────────────────────────────────
    static void read(byte[] bytes) {
        System.out.println("① 읽기 — Shop.class를 모델로 열어 금지 API 찾기");
        ClassModel cm = CF.parse(bytes);
        System.out.println("   " + cm.thisClass().asInternalName() + " · 버전 " + cm.majorVersion() + "." + cm.minorVersion() + " · " + bytes.length + "바이트 · 상수 풀 " + cm.constantPool().size() + "칸");
        for (MethodModel mm : cm.methods()) {
            CodeModel code = mm.code().orElse(null);
            if (code == null) continue;
            int n = 0;
            List<String> hits = new ArrayList<>();
            for (CodeElement e : code) {
                if (e instanceof Instruction) n++;
                if (e instanceof InvokeInstruction ii) {
                    String sig = ii.owner().asInternalName() + "." + ii.name().stringValue();
                    if (sig.equals("java/io/PrintStream.println") || sig.equals("java/lang/Thread.sleep") || sig.equals("java/lang/System.exit"))
                        hits.add(ii.opcode().name().toLowerCase() + " " + sig + ii.type().stringValue());
                }
            }
            System.out.printf("   %-8s %-28s 명령 %2d개 %s%n", mm.methodName().stringValue(), mm.methodType().stringValue(), n, hits.isEmpty() ? "" : "⚠ " + hits);
        }
    }

    // ── ② 고치기 ───────────────────────────────────────────
    static final ClassDesc TRACE = ClassDesc.of("BytecodeLab$Trace"), AUDIT = ClassDesc.of("BytecodeLab$Audit"), PRINT_STREAM = ClassDesc.of("java.io.PrintStream");

    static CodeTransform traceFor(String method) {
        return new CodeTransform() {
            @Override public void atStart(CodeBuilder b) { b.ldc(method).invokestatic(TRACE, "enter", MethodTypeDesc.of(CD_void, CD_String)); }
            @Override public void accept(CodeBuilder b, CodeElement e) {
                if (e instanceof ReturnInstruction) b.ldc(method).invokestatic(TRACE, "exit", MethodTypeDesc.of(CD_void, CD_String));
                b.with(e);
            }
        };
    }
    // System.out.println(String) → Audit.println(PrintStream, String) : 스택 모양(받는 객체 + 인자)이 같아서 명령 하나만 바꾸면 됨
    static final CodeTransform REDIRECT_PRINTLN = (b, e) -> {
        if (e instanceof InvokeInstruction ii && ii.opcode() == Opcode.INVOKEVIRTUAL && ii.owner().asInternalName().equals("java/io/PrintStream")
                && ii.name().equalsString("println") && ii.type().equalsString("(Ljava/lang/String;)V"))
            b.invokestatic(AUDIT, "println", MethodTypeDesc.of(CD_void, PRINT_STREAM, CD_String));
        else b.with(e);
    };

    static void transform(byte[] bytes) throws Exception {
        System.out.println("\n② 고치기 — 소스 없이 Shop.class를 바꿔서 새 로더로 올리기");
        System.out.println("   [원본]");
        ((ShopApi) new Shop()).order("책", 2);
        ClassModel cm = CF.parse(bytes);
        byte[] changed = CF.transformClass(cm, (cb, ce) -> {
            if (ce instanceof MethodModel mm && !mm.methodName().equalsString("<init>"))
                cb.transformMethod(mm, MethodTransform.transformingCode(traceFor(mm.methodName().stringValue()).andThen(REDIRECT_PRINTLN)));
            else cb.with(ce);
        });
        System.out.println("   바이트 " + bytes.length + " → " + changed.length + " · 검증 오류 " + CF.verify(changed).size() + "개");
        if (System.getProperty("dump") != null) {                       // -Ddump=폴더 → 고친 Shop.class를 저장해 javap로 보기
            java.nio.file.Path dir = java.nio.file.Path.of(System.getProperty("dump"));
            java.nio.file.Files.createDirectories(dir);
            java.nio.file.Files.write(dir.resolve("Shop.class"), changed);
        }
        Class<?> c = new OneClassLoader("Shop", changed).loadClass("Shop");
        System.out.println("   [고친 클래스] 로더 " + c.getClassLoader().getClass().getSimpleName() + " · 원본과 같은 클래스? " + (c == Shop.class));
        Constructor<?> ctor = c.getDeclaredConstructor();
        System.out.println("   패키지 범위 생성자 newInstance → " + attempt(ctor::newInstance) + "  ← 로더가 다르면 다른 '런타임 패키지'");
        ctor.setAccessible(true);
        ((ShopApi) ctor.newInstance()).order("책", 2);
        System.out.println("   Audit가 모은 줄 " + Audit.LINES);
    }

    /** 이름 하나만 직접 정의하고 나머지는 부모에게 맡기는 로더 */
    static final class OneClassLoader extends ClassLoader {
        final String name; final byte[] bytes;
        OneClassLoader(String name, byte[] bytes) { super(BytecodeLab.class.getClassLoader()); this.name = name; this.bytes = bytes; }
        @Override protected Class<?> loadClass(String n, boolean resolve) throws ClassNotFoundException {
            if (n.equals(name)) { synchronized (getClassLoadingLock(n)) { Class<?> c = findLoadedClass(n); return c != null ? c : defineClass(n, bytes, 0, bytes.length); } }
            return super.loadClass(n, resolve);
        }
    }

    // ── ③ 만들기 ───────────────────────────────────────────
    static Accessor makeAccessor() throws Exception {
        byte[] bytes = accessorBytes("Person$$Accessor");
        MethodHandles.Lookup host = MethodHandles.privateLookupIn(Person.class, MethodHandles.lookup());
        long t = System.nanoTime();
        Class<?> c = host.defineHiddenClass(bytes, true, MethodHandles.Lookup.ClassOption.NESTMATE).lookupClass();
        DEFINE_NS = System.nanoTime() - t;
        GEN_BYTES = bytes.length;
        return (Accessor) c.getDeclaredConstructor().newInstance();
    }
    static byte[] accessorBytes(String name) {
        ClassDesc person = ClassDesc.of("Person"), self = ClassDesc.of(name), acc = ClassDesc.of("Accessor");
        String[] fields = { "name", "city", "email", "phone" };
        byte[] bytes = CF.build(self, clb -> {
            clb.withFlags(ClassFile.ACC_FINAL | ClassFile.ACC_SUPER).withInterfaceSymbols(acc);
            clb.withMethodBody(INIT_NAME, MTD_void, ClassFile.ACC_PUBLIC, cob -> cob.aload(0).invokespecial(CD_Object, INIT_NAME, MTD_void).return_());
            clb.withMethodBody("get", MethodTypeDesc.of(CD_Object, CD_Object, CD_int), ClassFile.ACC_PUBLIC, cob -> {
                Label dflt = cob.newLabel();
                List<SwitchCase> cases = new ArrayList<>();
                Label[] labels = new Label[fields.length];
                for (int i = 0; i < fields.length; i++) { labels[i] = cob.newLabel(); cases.add(SwitchCase.of(i, labels[i])); }
                cob.iload(2).tableswitch(0, fields.length - 1, dflt, cases);
                for (int i = 0; i < fields.length; i++)
                    cob.labelBinding(labels[i]).aload(1).checkcast(person).getfield(person, fields[i], CD_String).areturn();   // private 필드를 바로 getfield
                cob.labelBinding(dflt).aconst_null().areturn();
            });
        });
        return bytes;
    }
    static long DEFINE_NS; static int GEN_BYTES;

    static void generate() throws Throwable {
        System.out.println("\n③ 만들기 — Person의 필드 접근기를 숨은 클래스로 생성");
        Accessor gen = makeAccessor();
        Class<?> k = gen.getClass();
        Person p = new Person("민수", "부산", "m@x.kr", "010-1");
        System.out.println("   " + k.getName().replaceAll("0x[0-9a-f]+", "0x…") + " · hidden " + k.isHidden() + " · " + GEN_BYTES + "바이트 · 정의 " + DEFINE_NS / 1000 + " µs · 둥지 주인 " + k.getNestHost().getSimpleName());
        System.out.println("   get(p, 0..3) → " + gen.get(p, 0) + ", " + gen.get(p, 1) + ", " + gen.get(p, 2) + ", " + gen.get(p, 3) + "   ← Person의 private 필드");
        String nm = k.getName();
        System.out.println("   Class.forName(\"" + nm.replaceAll("0x[0-9a-f]+", "0x…") + "\") → " + attempt(() -> Class.forName(nm)));
        MethodHandles.Lookup host = MethodHandles.privateLookupIn(Person.class, MethodHandles.lookup());
        System.out.println("   NESTMATE 없이 숨은 클래스로 → get(p, 0) " + attempt(() -> ((Accessor) host.defineHiddenClass(accessorBytes("Person$$Accessor"), true)
                .lookupClass().getDeclaredConstructor().newInstance()).get(p, 0)));
        System.out.println("   일반 클래스로 defineClass → get(p, 0) " + attempt(() -> ((Accessor) host.defineClass(accessorBytes("Person$$PlainAccessor"))
                .getDeclaredConstructor().newInstance()).get(p, 0)));
        Field f = Person.class.getDeclaredField("name");
        System.out.println("   Person.name 수식어 " + Modifier.toString(f.getModifiers()));

        // 비용: 19-06 ⑥과 같은 직렬화기 흉내
        Person[] people = new Person[1_000];
        for (int i = 0; i < people.length; i++) people[i] = new Person("이름" + i, "도시" + (i % 7), "m" + i + "@x.kr", "010-" + (1000 + i));
        Field[] fs = new Field[4];
        String[] names = { "name", "city", "email", "phone" };
        for (int i = 0; i < 4; i++) { fs[i] = Person.class.getDeclaredField(names[i]); fs[i].setAccessible(true); }
        Map<String, Body> bodies = new LinkedHashMap<>();
        bodies.put("Field.get (배열 순회)", () -> { long s = 0; for (Person q : people) for (Field x : fs) s += ((String) x.get(q)).length(); return s; });
        bodies.put("생성한 접근기 get(p, i)", () -> { long s = 0; for (Person q : people) for (int i = 0; i < 4; i++) s += ((String) gen.get(q, i)).length(); return s; });
        bodies.put("직접 필드 읽기(같은 둥지)", () -> { long s = 0; for (Person q : people) s += q.directLength(); return s; });
        System.out.println("   비용 (필드 읽기 1번당, 2천 바퀴 × 5회 중 최소)");
        for (Map.Entry<String, Body> e : bodies.entrySet()) {
            long best = Long.MAX_VALUE, check = 0;
            for (int r = 0; r < 6; r++) {
                long t = System.nanoTime();
                for (int k2 = 0; k2 < 2_000; k2++) check += e.getValue().run();
                if (r > 0) best = Math.min(best, System.nanoTime() - t);
            }
            System.out.printf("     %-22s %5.2f ns   (합 %d)%n", e.getKey(), best / (2_000.0 * people.length * 4), check / 6 / 2_000);
        }
        // 클래스 생성 비용: 숨은 클래스 1,000개 — 바이트 만들기와 정의를 따로
        long t0 = System.nanoTime();
        List<byte[]> all = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) all.add(accessorBytes("Person$$Accessor"));
        long t1 = System.nanoTime();
        List<Class<?>> keep = new ArrayList<>();
        for (byte[] b : all) keep.add(host.defineHiddenClass(b, true, MethodHandles.Lookup.ClassOption.NESTMATE).lookupClass());
        long t2 = System.nanoTime();
        System.out.printf("   접근기 1,000개: 바이트 만들기 %.1f ms(개당 %.0f µs) · 숨은 클래스 정의 %.1f ms(개당 %.0f µs)%n",
                (t1 - t0) / 1e6, (t1 - t0) / 1e3 / 1_000, (t2 - t1) / 1e6, (t2 - t1) / 1e3 / 1_000);
    }
    interface Body { long run() throws Throwable; }

    // ── ④ 검증 ─────────────────────────────────────────────
    static byte[] absBytes(ClassFile cf, String name) {
        return cf.build(ClassDesc.of(name), clb -> clb.withMethodBody("abs", MethodTypeDesc.of(CD_int, CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC, cob -> {
            Label neg = cob.newLabel();
            cob.iload(0).iflt(neg).iload(0).ireturn();
            cob.labelBinding(neg).iload(0).ineg().ireturn();
        }));
    }
    static void verify() throws Throwable {
        System.out.println("\n④ 검증 — 스택 맵 프레임과 스택 깊이");
        byte[] good = absBytes(CF, "AbsGood");
        byte[] bad = absBytes(CF.withOptions(ClassFile.StackMapsOption.DROP_STACK_MAPS), "AbsNoFrames");
        System.out.println("   기본(스택 맵 자동 계산): " + good.length + "바이트 · StackMapTable " + hasAttr(good) + " · abs(-7) = "
                + (int) MethodHandles.lookup().findStatic(MethodHandles.lookup().defineClass(good), "abs", MethodType.methodType(int.class, int.class)).invokeExact(-7));
        System.out.println("   DROP_STACK_MAPS: " + bad.length + "바이트 · StackMapTable " + hasAttr(bad) + " · CF.verify → " + CF.verify(bad).stream().map(Throwable::getMessage).map(BytecodeLab::cut).toList());
        System.out.println("   그대로 정의 → " + attempt(() -> MethodHandles.lookup().defineClass(bad)) );
        System.out.println("   스택이 모자란 코드(iconst_1; iadd) 만들기 → " + attempt(() -> CF.build(ClassDesc.of("Broken"), clb -> clb.withMethodBody("f", MethodTypeDesc.of(CD_int), ClassFile.ACC_STATIC,
                cob -> cob.iconst_1().iadd().ireturn()))));
    }
    static boolean hasAttr(byte[] b) {
        return CF.parse(b).methods().stream().flatMap(m -> m.code().stream()).anyMatch(c -> c.findAttribute(Attributes.stackMapTable()).isPresent());
    }

    // ── ⑤ 버전 ─────────────────────────────────────────────
    static void version(byte[] shop) throws Throwable {
        System.out.println("\n⑤ 버전 — 클래스 파일 major 버전");
        System.out.println("   ClassFile.latestMajorVersion() = " + ClassFile.latestMajorVersion() + " · Shop.class = " + CF.parse(shop).majorVersion());
        byte[] future = shop.clone();
        future[7] = (byte) (ClassFile.latestMajorVersion() + 1);           // major 버전 바이트(6~7)를 미래 값으로
        System.out.println("   major " + (ClassFile.latestMajorVersion() + 1) + "로 바꾼 파일을 ClassFile API로 열기 → " + attempt(() -> CF.parse(future).methods().size()));
        System.out.println("   JVM에 올리기 → " + attempt(() -> new OneClassLoader("Shop", future).loadClass("Shop")));
    }

    interface Attempt { Object get() throws Throwable; }
    static String attempt(Attempt x) {
        try { Object r = x.get(); return "성공 " + (r instanceof byte[] b ? b.length + "바이트" : r instanceof Class<?> c ? c.getName() : String.valueOf(r)); }
        catch (Throwable t) { return t.getClass().getSimpleName() + ": " + cut(String.valueOf(t.getMessage())); }
    }
    static String cut(String s) { s = s.replaceAll("\\s+", " "); return s.length() > 150 ? s.substring(0, 150) + "…" : s; }

    // 고친 Shop(다른 로더)도 볼 수 있게 public으로 — 로더가 다르면 '같은 패키지'가 아니에요
    public interface ShopApi { void order(String item, int qty); }
    public static final class Trace {
        static final ThreadLocal<Deque<Long>> STARTS = ThreadLocal.withInitial(ArrayDeque::new);
        public static void enter(String m) { STARTS.get().push(System.nanoTime()); System.out.println("   → " + m); }
        public static void exit(String m) { long ns = System.nanoTime() - STARTS.get().pop(); System.out.println("   ← " + m + " (" + (ns >= 1_000_000 ? ns / 1_000_000 + " ms" : "<1 ms") + ")"); }
    }
    public static final class Audit {
        static final List<String> LINES = new ArrayList<>();
        public static void println(PrintStream out, String s) { LINES.add(s.strip()); out.println(s + "   [감사 기록됨]"); }
    }
}

class Shop implements BytecodeLab.ShopApi {
    public void order(String item, int qty) {
        int total = price(item) * qty;
        System.out.println("   주문 " + item + " × " + qty + " = " + total + "원");
    }
    int price(String item) {
        try { Thread.sleep(3); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        return item.length() * 6_000;
    }
}
interface Accessor { Object get(Object bean, int index); }
class Person {
    private final String name, city, email, phone;
    Person(String n, String c, String e, String p) { name = n; city = c; email = e; phone = p; }
    int directLength() { return name.length() + city.length() + email.length() + phone.length(); }
}
