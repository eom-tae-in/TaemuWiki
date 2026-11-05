import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/**
 * 15-14 객체의 메모리 레이아웃 — 할당 바이트로 잰 객체 크기, 필드 배치(오프셋), 헤더 설정별 차이
 * (기본 · Compact Object Headers · 압축 포인터 끄기), 마크 워드의 상태 변화.
 *   javac -d out LayoutDemo.java && java -Dstdout.encoding=UTF-8 -cp out LayoutDemo
 * (마크 워드와 오프셋은 sun.misc.Unsafe로 읽어요 — 관찰용일 뿐, 실무 코드에서 쓰지 마세요.)
 */
public class LayoutDemo {
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    static class B1 { byte b; }
    static class I1 { int i; }
    static class L1 { long l; }
    static class R1 { Object o; }
    static class Mix { byte a; long b; byte c; int d; Object e; short f; }   // 선언 순서는 뒤죽박죽
    static class Point { int x, y; }
    static class Sub extends Point { byte z; }

    static final com.sun.management.ThreadMXBean TMX = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    static long sizeOf(Supplier<?> s) {
        int n = 200_000;
        Object[] keep = new Object[n];
        for (int i = 0; i < 1000; i++) s.get();               // 준비
        long b0 = TMX.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < n; i++) keep[i] = s.get();
        long b1 = TMX.getCurrentThreadAllocatedBytes();
        return Math.round((b1 - b0) / (double) n);
    }

    public static void main(String[] a) throws Exception {
        if (a.length > 0) { child(a[0]); return; }
        String[][] modes = { { "기본(압축 oop·압축 클래스 포인터)" }, { "Compact Object Headers", "-XX:+UseCompactObjectHeaders" },
                { "압축 oop 끔", "-XX:-UseCompressedOops" } };
        Map<String, List<String>> sizes = new LinkedHashMap<>();
        for (String[] m : modes) sizes.put(m[0], run(m, "sizes"));
        System.out.println("① 객체 하나의 크기(바이트) — 스레드 할당 바이트 ÷ 20만 개");
        List<String> names = sizes.values().iterator().next().stream().map(l -> l.split("=")[0]).toList();
        System.out.printf("   %-26s", "객체"); for (String k : sizes.keySet()) System.out.printf("%-14s", k.length() > 12 ? k.substring(0, 12) : k); System.out.println();
        for (int i = 0; i < names.size(); i++) {
            System.out.printf("   %-26s", names.get(i));
            for (List<String> v : sizes.values()) System.out.printf("%-14s", v.get(i).split("=")[1]);
            System.out.println();
        }
        for (String[] m : new String[][] { modes[0], modes[1] }) {
            System.out.println("② 필드 오프셋 — " + m[0]);
            for (String l : run(m, "offsets")) System.out.println("   " + l);
        }
        System.out.println("③ 마크 워드(헤더의 첫 8바이트)의 변화 — 기본 설정");
        for (String l : run(modes[0], "mark")) System.out.println("   " + l);
    }

    static void child(String mode) throws Exception {
        switch (mode) {
            case "sizes" -> {
                Map<String, Supplier<?>> m = new LinkedHashMap<>();
                m.put("new Object()", Object::new);
                m.put("Integer(1000)", () -> Integer.valueOf(1000 + (int) (System.nanoTime() & 1)));
                m.put("Long(1000L)", () -> Long.valueOf(1000L + (System.nanoTime() & 1)));
                m.put("B1 {byte}", B1::new); m.put("I1 {int}", I1::new); m.put("L1 {long}", L1::new); m.put("R1 {Object}", R1::new);
                m.put("Point {int x,y}", Point::new); m.put("Sub extends Point {byte}", Sub::new);
                m.put("Mix {byte,long,byte,int,Object,short}", Mix::new);
                m.put("new int[0]", () -> new int[0]); m.put("new int[1]", () -> new int[1]); m.put("new int[2]", () -> new int[2]);
                m.put("new byte[5]", () -> new byte[5]); m.put("new long[1]", () -> new long[1]); m.put("new Object[2]", () -> new Object[2]);
                m.put("new String(\"ab\") 객체만", () -> new String("ab"));
                m.put("new ArrayList<>()", ArrayList::new); m.put("new HashMap<>()", HashMap::new);
                for (var e : m.entrySet()) System.out.println(e.getKey() + "=" + sizeOf(e.getValue()));
            }
            case "offsets" -> {
                sun.misc.Unsafe u = unsafe();
                for (Class<?> c : new Class<?>[] { Mix.class, Sub.class }) {
                    List<Field> fs = new ArrayList<>();
                    for (Class<?> k = c; k != Object.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) fs.add(f);
                    fs.sort(Comparator.comparingLong(u::objectFieldOffset));
                    StringBuilder sb = new StringBuilder(c.getSimpleName() + ": ");
                    for (Field f : fs) sb.append(f.getType().getSimpleName()).append(' ').append(f.getName()).append('@').append(u.objectFieldOffset(f)).append("  ");
                    System.out.println(sb.toString().trim());
                }
                System.out.println("int[]의 첫 원소 위치(배열 헤더 크기): " + u.arrayBaseOffset(int[].class) + " · long[]: " + u.arrayBaseOffset(long[].class) + " · Object[]: " + u.arrayBaseOffset(Object[].class));
            }
            case "mark" -> {
                sun.misc.Unsafe u = unsafe();
                Object o = new Object();
                System.out.println("새 객체           " + bits(u.getLong(o, 0L)));
                int h = System.identityHashCode(o);
                System.out.println("identityHashCode " + bits(u.getLong(o, 0L)) + "  (hash=0x" + Integer.toHexString(h) + ")");
                synchronized (o) { System.out.println("synchronized 안   " + bits(u.getLong(o, 0L))); }
                System.out.println("synchronized 뒤   " + bits(u.getLong(o, 0L)));
                Object p = new Object(); List<byte[]> junk = new ArrayList<>();
                StringBuilder ages = new StringBuilder();
                for (int g = 0; g < 4; g++) {
                    ages.append(((u.getLong(p, 0L) >>> 3) & 0xF)).append(' ');
                    for (int i = 0; i < 40_000; i++) { junk.add(new byte[1024]); if (junk.size() > 2000) junk.clear(); }   // 젊은 GC를 몇 번 일으킴
                }
                System.out.println("젊은 GC를 겪으며 나이(age 4비트): " + ages.toString().trim());
            }
        }
    }
    static String bits(long m) {
        String s = String.format("%64s", Long.toBinaryString(m)).replace(' ', '0');
        return "0x" + String.format("%016x", m) + "  끝 3비트=" + s.substring(61) + "  age=" + ((m >>> 3) & 0xF);
    }
    static sun.misc.Unsafe unsafe() throws Exception {
        Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe"); f.setAccessible(true); return (sun.misc.Unsafe) f.get(null);
    }

    static List<String> run(String[] m, String mode) throws Exception {
        List<String> c = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--sun-misc-unsafe-memory-access=allow", "-Xmx512m"));
        c.addAll(Arrays.asList(m).subList(1, m.length));
        c.addAll(List.of("-cp", System.getProperty("java.class.path"), "LayoutDemo", mode));
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up") && !l.startsWith("WARNING")).toList();
        p.waitFor();
        return out;
    }
}
