import java.lang.invoke.*;
import java.lang.reflect.*;
import java.nio.*;
import java.util.*;
import java.util.function.*;

import static java.lang.invoke.MethodType.methodType;

/**
 * 19-06 MethodHandle·VarHandle — 리플렉션과의 차이
 *   ① 권한: 언제 검사하나 (리플렉션은 부를 때, 핸들은 만들 때 / Lookup은 권한 객체)
 *   ② 예외와 타입 (InvocationTargetException 없음, invokeExact·invoke·invokeWithArguments)
 *   ③ final 필드: Field.set vs VarHandle vs unreflectSetter
 *   ④ VarHandle: 접근 모드, 정확한 호출, 바이트 배열 보기
 *   ⑤ 핸들을 인터페이스로: MethodHandleProxies vs LambdaMetafactory
 *   ⑥ 비용: 필드 네 개를 읽는 직렬화기를 다섯 가지로
 *   javac -d out HandleLab.java && java -Dstdout.encoding=UTF-8 -cp out HandleLab
 */
public class HandleLab {
    public static void main(String[] a) throws Throwable {
        rights();
        exceptionsAndTypes();
        finals();
        varHandles();
        asInterface();
        cost();
    }

    // ── ① 권한 ─────────────────────────────────────────────
    static void rights() throws Throwable {
        System.out.println("① 권한 — 리플렉션은 부를 때마다, 핸들은 만들 때 한 번");
        Vault v = new Vault();
        Method m = Vault.class.getDeclaredMethod("secret", int.class);
        System.out.println("   리플렉션 m.invoke(v, 1) → " + attempt(() -> m.invoke(v, 1)));
        System.out.println("   핸들 lookup().findVirtual(Vault, \"secret\") → " + attempt(() -> MethodHandles.lookup().findVirtual(Vault.class, "secret", methodType(int.class, int.class))));
        MethodHandle given = Vault.handOut();                       // Vault가 직접 만들어 건네준 핸들
        System.out.println("   Vault가 건네준 핸들 invokeExact(v, 1) → " + (int) given.invokeExact(v, 1) + "   ← 부를 때는 검사 없음");
        MethodHandles.Lookup vaultLookup = Vault.lookupFor();      // Vault가 자기 Lookup을 건네주면
        System.out.println("   Vault의 Lookup으로 findVirtual → " + (int) vaultLookup.findVirtual(Vault.class, "secret", methodType(int.class, int.class)).invokeExact(v, 2)
                + " · lookupModes " + modes(vaultLookup));
        MethodHandles.Lookup mine = MethodHandles.lookup();
        System.out.println("   내 Lookup " + mine.lookupClass().getSimpleName() + " · " + modes(mine));
        MethodHandles.Lookup deep = MethodHandles.privateLookupIn(Vault.class, mine);
        System.out.println("   privateLookupIn(Vault, 내 Lookup) → " + deep.lookupClass().getSimpleName() + " · " + modes(deep) + " · secret(3) = "
                + (int) deep.findVirtual(Vault.class, "secret", methodType(int.class, int.class)).invokeExact(v, 3));
        System.out.println("   privateLookupIn(String, 내 Lookup) → " + attempt(() -> MethodHandles.privateLookupIn(String.class, mine)));
        MethodHandles.Lookup weak = mine.dropLookupMode(MethodHandles.Lookup.PRIVATE);
        System.out.println("   dropLookupMode(PRIVATE) → " + modes(weak) + " · 같은 클래스의 private findStatic → "
                + attempt(() -> weak.findStatic(HandleLab.class, "hidden", methodType(String.class))));
        System.out.println("   publicLookup() → " + modes(MethodHandles.publicLookup()));
    }
    private static String hidden() { return "숨김"; }
    static String modes(MethodHandles.Lookup l) {
        int m = l.lookupModes();
        List<String> s = new ArrayList<>();
        String[] names = { "PUBLIC", "PRIVATE", "PROTECTED", "PACKAGE", "MODULE", "UNCONDITIONAL", "ORIGINAL" };
        int[] bits = { MethodHandles.Lookup.PUBLIC, MethodHandles.Lookup.PRIVATE, MethodHandles.Lookup.PROTECTED, MethodHandles.Lookup.PACKAGE,
                MethodHandles.Lookup.MODULE, MethodHandles.Lookup.UNCONDITIONAL, MethodHandles.Lookup.ORIGINAL };
        for (int i = 0; i < bits.length; i++) if ((m & bits[i]) != 0) s.add(names[i]);
        return s.toString();
    }

    // ── ② 예외와 타입 ───────────────────────────────────────
    static void exceptionsAndTypes() throws Throwable {
        System.out.println("\n② 예외와 타입");
        Method rm = HandleLab.class.getDeclaredMethod("boom", int.class);
        MethodHandle mh = MethodHandles.lookup().findStatic(HandleLab.class, "boom", methodType(int.class, int.class));
        System.out.println("   리플렉션 rm.invoke(null, 0) → " + attempt(() -> rm.invoke(null, 0)));
        System.out.println("   핸들 mh.invokeExact(0)      → " + attempt(() -> { int r = (int) mh.invokeExact(0); return r; }));
        MethodHandle twice = MethodHandles.lookup().findStatic(HandleLab.class, "twice", methodType(int.class, int.class));
        System.out.println("   twice.type() = " + twice.type());
        System.out.println("   (int) twice.invokeExact(21)          → " + (int) twice.invokeExact(21));
        System.out.println("   (Object) twice.invokeExact(21)       → " + attempt(() -> { Object o = twice.invokeExact(21); return o; }));
        System.out.println("   (int) twice.invokeExact((Integer)21) → " + attempt(() -> { int r = (int) twice.invokeExact(Integer.valueOf(21)); return r; }));
        System.out.println("   (long) twice.invoke((Integer)21)     → " + (long) twice.invoke(Integer.valueOf(21)) + "   ← invoke는 asType으로 맞춰 줌");
        System.out.println("   twice.invoke(\"21\")                   → " + attempt(() -> twice.invoke("21")));
        System.out.println("   twice.invokeWithArguments(List.of(21)) → " + twice.invokeWithArguments(List.of(21)) + "   ← 리플렉션처럼 Object로");
    }
    static int boom(int x) { throw new IllegalStateException("재고 없음"); }
    static int twice(int x) { return x * 2; }

    // ── ③ final 필드 ───────────────────────────────────────
    static void finals() throws Throwable {
        System.out.println("\n③ final 필드 — 리플렉션은 바꿔 주고, VarHandle은 거부");
        Box b = new Box(1);
        Field f = Box.class.getDeclaredField("v");
        f.setAccessible(true);
        f.setInt(b, 2);
        System.out.println("   Field.setInt(final v, 2) → v = " + b.v);
        VarHandle vh = MethodHandles.privateLookupIn(Box.class, MethodHandles.lookup()).findVarHandle(Box.class, "v", int.class);
        System.out.println("   VarHandle get → " + (int) vh.get(b) + " · SET 지원? " + vh.isAccessModeSupported(VarHandle.AccessMode.SET)
                + " · CAS 지원? " + vh.isAccessModeSupported(VarHandle.AccessMode.COMPARE_AND_SET));
        System.out.println("   VarHandle set(b, 3) → " + attempt(() -> { vh.set(b, 3); return null; }));
        System.out.println("   lookup.unreflectSetter(f) (setAccessible한 Field) → " + attempt(() -> {
            MethodHandle s = MethodHandles.lookup().unreflectSetter(f); s.invokeExact(b, 4); return "v = " + b.v; }));
        Field g = Box.class.getDeclaredField("v");                  // setAccessible 안 한 새 Field
        System.out.println("   lookup.unreflectSetter(새 Field) → " + attempt(() -> MethodHandles.lookup().unreflectSetter(g)));
    }

    // ── ④ VarHandle ───────────────────────────────────────
    static void varHandles() throws Throwable {
        System.out.println("\n④ VarHandle — 접근 모드, 정확한 호출, 바이트 배열 보기");
        VarHandle hits = MethodHandles.lookup().findVarHandle(Counter.class, "hits", int.class);
        Counter c = new Counter();
        System.out.println("   hits.varType()=" + hits.varType().getSimpleName() + " · coordinateTypes=" + hits.coordinateTypes().stream().map(Class::getSimpleName).toList());
        System.out.println("   GET 모드 타입 " + hits.accessModeType(VarHandle.AccessMode.GET) + " · CAS 모드 타입 " + hits.accessModeType(VarHandle.AccessMode.COMPARE_AND_SET));
        boolean ok = hits.compareAndSet(c, 0, 5);
        int prev = (int) hits.getAndAdd(c, 10);
        System.out.println("   compareAndSet(0→5) " + ok + " · getAndAdd(10) 이전값 " + prev + " · 지금 " + (int) hits.getVolatile(c));
        Object boxed = hits.get(c);                                  // 반환을 Object로 받음 → 기본 동작은 맞춰 줌(박싱)
        System.out.println("   Object o = hits.get(c) → " + boxed + " (" + boxed.getClass().getSimpleName() + ")");
        VarHandle exact = hits.withInvokeExactBehavior();
        System.out.println("   withInvokeExactBehavior: Object o = exact.get(c) → " + attempt(() -> { Object o = exact.get(c); return o; }));
        System.out.println("   withInvokeExactBehavior: (int) exact.get(c)      → " + (int) exact.get(c));
        MethodHandle asMh = hits.toMethodHandle(VarHandle.AccessMode.GET_AND_ADD);
        System.out.println("   toMethodHandle(GET_AND_ADD).type() = " + asMh.type());

        byte[] packet = { 0x01, 0x00, 0x00, 0x00, (byte) 0xFF, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x7F };
        VarHandle le = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
        VarHandle be = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.BIG_ENDIAN);
        System.out.println("   byte[] 12칸을 int로 보기 LE: " + (int) le.get(packet, 0) + ", " + (int) le.get(packet, 4) + ", " + (int) le.get(packet, 8)
                + " · BE: " + (int) be.get(packet, 0) + ", " + (int) be.get(packet, 4) + ", " + (int) be.get(packet, 8));
        System.out.println("   le.get(packet, 9) (범위 밖) → " + attempt(() -> (int) le.get(packet, 9)));
        System.out.println("   le.get(packet, 1) (안 맞는 위치, plain) → " + (int) le.get(packet, 1) + " · getVolatile → " + attempt(() -> (int) le.getVolatile(packet, 1)));
    }

    // ── ⑤ 핸들을 인터페이스로 ─────────────────────────────────
    static void asInterface() throws Throwable {
        System.out.println("\n⑤ 핸들을 인터페이스로");
        MethodHandles.Lookup L = MethodHandles.lookup();
        MethodHandle twice = L.findStatic(HandleLab.class, "twice", methodType(int.class, int.class));
        IntUnaryOperator viaProxy = MethodHandleProxies.asInterfaceInstance(IntUnaryOperator.class, twice);
        CallSite cs = LambdaMetafactory.metafactory(L, "applyAsInt", methodType(IntUnaryOperator.class), methodType(int.class, int.class), twice, methodType(int.class, int.class));
        IntUnaryOperator viaLmf = (IntUnaryOperator) cs.getTarget().invokeExact();
        IntUnaryOperator viaLambda = HandleLab::twice;
        for (Object[] row : new Object[][] { { "MethodHandleProxies", viaProxy }, { "LambdaMetafactory", viaLmf }, { "메서드 참조", viaLambda } }) {
            Class<?> k = row[1].getClass();
            System.out.printf("   %-20s applyAsInt(21)=%d · 클래스 %s · hidden %s · Proxy? %s%n", row[0], ((IntUnaryOperator) row[1]).applyAsInt(21),
                    k.getName().replaceAll("0x[0-9a-f]+", "0x…"), k.isHidden(), Proxy.isProxyClass(k));
        }
        System.out.println("   isWrapperInstance(viaProxy) " + MethodHandleProxies.isWrapperInstance(viaProxy) + " · wrapperInstanceTarget == twice? "
                + (MethodHandleProxies.wrapperInstanceTarget(viaProxy) == twice));
        System.out.println("   viaProxy.toString() → " + viaProxy.toString().replaceAll("0x[0-9a-f]+", "0x…").replaceAll("@[0-9a-f]+", "@…"));
    }

    // ── ⑥ 비용: 필드 네 개를 읽어 길이를 더하는 '직렬화기' ─────────────
    static final int N = 1_000;
    static final Person[] PEOPLE = new Person[N];
    static final Field[] FIELDS = new Field[4];
    static final MethodHandle[] HANDLES = new MethodHandle[4];
    static final VarHandle[] VHS = new VarHandle[4];
    static final List<Function<Object, Object>> FUNCS = new ArrayList<>();
    static final List<Function<Object, Object>> PROXIES = new ArrayList<>();
    static final MethodHandle MH_NAME, MH_CITY, MH_EMAIL, MH_PHONE;   // static final 상수 핸들
    static {
        try {
            MethodHandles.Lookup L = MethodHandles.lookup();
            String[] names = { "name", "city", "email", "phone" };
            for (int i = 0; i < 4; i++) {
                FIELDS[i] = Person.class.getDeclaredField(names[i]);
                HANDLES[i] = L.unreflectGetter(FIELDS[i]).asType(methodType(Object.class, Object.class));
                VHS[i] = L.findVarHandle(Person.class, names[i], String.class);
                MethodHandle getter = L.findVirtual(Person.class, "get" + Character.toUpperCase(names[i].charAt(0)) + names[i].substring(1), methodType(String.class));
                @SuppressWarnings("unchecked")
                Function<Object, Object> fn = (Function<Object, Object>) LambdaMetafactory.metafactory(L, "apply", methodType(Function.class),
                        methodType(Object.class, Object.class), getter, methodType(String.class, Person.class)).getTarget().invokeExact();
                FUNCS.add(fn);
                @SuppressWarnings("unchecked")
                Function<Object, Object> px = MethodHandleProxies.asInterfaceInstance(Function.class, getter.asType(methodType(Object.class, Object.class)));
                PROXIES.add(px);
            }
            MH_NAME = L.findGetter(Person.class, "name", String.class);
            MH_CITY = L.findGetter(Person.class, "city", String.class);
            MH_EMAIL = L.findGetter(Person.class, "email", String.class);
            MH_PHONE = L.findGetter(Person.class, "phone", String.class);
            for (int i = 0; i < N; i++) PEOPLE[i] = new Person("이름" + i, "도시" + (i % 7), "m" + i + "@x.kr", "010-" + (1000 + i));
        } catch (Throwable t) { throw new ExceptionInInitializerError(t); }
    }
    interface Body { long run() throws Throwable; }
    static void cost() throws Throwable {
        System.out.println("\n⑥ 비용 — 객체 1,000개 × 필드 4개를 읽어 길이 합 (필드 읽기 1번당 ns, 2천 바퀴 × 5회 중 최소)");
        Map<String, Body> bodies = new LinkedHashMap<>();
        bodies.put("직접 필드 읽기", () -> { long s = 0; for (Person p : PEOPLE) s += p.name.length() + p.city.length() + p.email.length() + p.phone.length(); return s; });
        bodies.put("static final 핸들 4개", () -> { long s = 0; for (Person p : PEOPLE) s += ((String) MH_NAME.invokeExact(p)).length() + ((String) MH_CITY.invokeExact(p)).length()
                + ((String) MH_EMAIL.invokeExact(p)).length() + ((String) MH_PHONE.invokeExact(p)).length(); return s; });
        bodies.put("Field.get (배열 순회)", () -> { long s = 0; for (Person p : PEOPLE) for (Field f : FIELDS) s += ((String) f.get(p)).length(); return s; });
        bodies.put("MethodHandle (배열 순회)", () -> { long s = 0; for (Person p : PEOPLE) for (MethodHandle h : HANDLES) s += ((String) (Object) h.invokeExact((Object) p)).length(); return s; });
        bodies.put("VarHandle (배열 순회)", () -> { long s = 0; for (Person p : PEOPLE) for (VarHandle v : VHS) s += ((String) v.get(p)).length(); return s; });
        bodies.put("LambdaMetafactory 함수", () -> { long s = 0; for (Person p : PEOPLE) for (Function<Object, Object> f : FUNCS) s += ((String) f.apply(p)).length(); return s; });
        bodies.put("MethodHandleProxies", () -> { long s = 0; for (Person p : PEOPLE) for (Function<Object, Object> f : PROXIES) s += ((String) f.apply(p)).length(); return s; });
        for (Map.Entry<String, Body> e : bodies.entrySet()) {
            long best = Long.MAX_VALUE, check = 0;
            for (int r = 0; r < 6; r++) {
                long t = System.nanoTime();
                for (int k = 0; k < 2_000; k++) check += e.getValue().run();
                if (r > 0) best = Math.min(best, System.nanoTime() - t);
            }
            System.out.printf("   %-24s %6.2f ns   (합 %d)%n", e.getKey(), best / (2_000.0 * N * 4), check / 6 / 2_000);
        }
    }

    interface Attempt { Object get() throws Throwable; }
    static String attempt(Attempt x) {
        try { Object r = x.get(); return "성공 " + (r instanceof MethodHandle mh ? "핸들 " + mh.type() : r instanceof MethodHandles.Lookup l ? "Lookup " + l : String.valueOf(r)); }
        catch (Throwable t) {
            String msg = t.getMessage() == null ? "" : t.getMessage().replaceAll("\\s+", " ");
            if (msg.length() > 110) msg = msg.substring(0, 110) + "…";
            return t.getClass().getSimpleName() + (t.getCause() != null ? " ← " + t.getCause().getClass().getSimpleName() + ": " + t.getCause().getMessage() : ": " + msg);
        }
    }
}

class Vault {
    private int secret(int x) { return 1000 + x; }
    static MethodHandle handOut() throws ReflectiveOperationException {
        return MethodHandles.lookup().findVirtual(Vault.class, "secret", MethodType.methodType(int.class, int.class));
    }
    static MethodHandles.Lookup lookupFor() { return MethodHandles.lookup(); }
}
class Box { final int v; Box(int v) { this.v = v; } }
class Counter { volatile int hits; }
class Person {
    final String name, city, email, phone;
    Person(String n, String c, String e, String p) { name = n; city = c; email = e; phone = p; }
    String getName() { return name; } String getCity() { return city; } String getEmail() { return email; } String getPhone() { return phone; }
}
