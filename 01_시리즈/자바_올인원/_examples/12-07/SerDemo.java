import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * 12-07 직렬화 실습 ①③④⑤⑥⑦ (②는 versions.sh)
 */
public class SerDemo {
    public static void main(String[] args) throws Exception {
        Set<String> only = new HashSet<>(Arrays.asList(args));
        if (only.isEmpty() || only.contains("1")) basics();
        if (only.isEmpty() || only.contains("3")) bypassConstructor();
        if (only.isEmpty() || only.contains("4")) singleton();
        if (only.isEmpty() || only.contains("5")) sameObjectTwice();
        if (only.isEmpty() || only.contains("6")) filters();
        if (only.isEmpty() || only.contains("7")) sizeAndSpeed();
    }

    static byte[] ser(Object... objs) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (ObjectOutputStream out = new ObjectOutputStream(b)) { for (Object o : objs) out.writeObject(o); }
        return b.toByteArray();
    }

    static Object de(byte[] bytes) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) { return in.readObject(); }
    }

    // ① 무엇이 저장되고 무엇이 빠지나
    static class Account implements Serializable {
        static int created = 0;                      // static: 객체가 아니라 클래스의 것
        String owner;
        long balance;
        transient String password;                   // transient: 저장하지 않음
        transient int cacheHits = 42;
        Account(String owner, long balance, String password) { this.owner = owner; this.balance = balance; this.password = password; created++; }
    }

    static void basics() throws Exception {
        Account a = new Account("kim", 1000, "s3cret");
        byte[] bytes = ser(a);
        Account.created = 99;
        Account b = (Account) de(bytes);
        String text = new String(bytes, StandardCharsets.ISO_8859_1).replaceAll("[^\\x20-\\x7E]", ".");
        System.out.println("① Account 하나 → " + bytes.length + "바이트 · 앞 4바이트 " + HexFormat.ofDelimiter(" ").formatHex(bytes, 0, 4).toUpperCase()
                + " · 안에 보이는 글자: " + text.replaceAll("\\.{2,}", "…"));
        System.out.println("   복원 → owner=" + b.owner + " balance=" + b.balance + " password=" + b.password + " cacheHits=" + b.cacheHits
                + " (필드 초기값 42도 안 돌아옴) · 같은 객체? " + (a == b) + " · static created = " + Account.created + " (저장 안 됨)");
    }

    // ③ 복원은 생성자를 건너뛰어요 — 바이트를 고치면 불변식이 깨져요
    static class Range implements Serializable {
        final int lo, hi;
        Range(int lo, int hi) {
            if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi);
            this.lo = lo; this.hi = hi;
        }
        @Override public String toString() { return "Range[" + lo + ".." + hi + "]"; }
    }

    static class SafeRange implements Serializable {
        final int lo, hi;
        SafeRange(int lo, int hi) { if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi); this.lo = lo; this.hi = hi; }
        @Serial private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
            in.defaultReadObject();
            if (lo > hi) throw new InvalidObjectException("lo > hi: " + lo + " > " + hi);   // 복원 때도 검사
        }
    }

    record RecRange(int lo, int hi) implements Serializable {
        RecRange { if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi); }
    }

    /** 마지막 int 두 개(필드 hi, lo — 기본형 필드는 이름순으로 저장)를 바꿔 치기 */
    static byte[] tamper(byte[] b, int hi, int lo) {
        byte[] c = b.clone();
        int p = c.length - 8;
        for (int v : new int[]{hi, lo}) { c[p++] = (byte) (v >>> 24); c[p++] = (byte) (v >>> 16); c[p++] = (byte) (v >>> 8); c[p++] = (byte) v; }
        return c;
    }

    static void bypassConstructor() throws Exception {
        String direct;
        try { new Range(10, 5); direct = "만들어짐"; } catch (IllegalArgumentException e) { direct = "IllegalArgumentException(" + e.getMessage() + ")"; }
        Object r = de(tamper(ser(new Range(1, 5)), 5, 10));
        String safe, rec;
        try { safe = String.valueOf(de(tamper(ser(new SafeRange(1, 5)), 5, 10))); } catch (InvalidObjectException e) { safe = "InvalidObjectException(" + e.getMessage() + ")"; }
        byte[] rb = ser(new RecRange(1, 5));
        try { rec = String.valueOf(de(tamper(rb, 5, 10))); } catch (InvalidObjectException e) { rec = "InvalidObjectException(" + e.getMessage() + ")"; }
        System.out.println("③ new Range(10, 5) → " + direct + "\n   바이트를 고쳐 복원: Range → " + r + " (생성자 검사 통과 없이!) · readObject로 검사 → " + safe
                + "\n   record → " + rec);
    }

    // ④ 싱글턴은 복원하면 둘이 돼요
    static class Config implements Serializable {
        static final Config INSTANCE = new Config();
        private Config() {}
    }
    static class SafeConfig implements Serializable {
        static final SafeConfig INSTANCE = new SafeConfig();
        private SafeConfig() {}
        @Serial private Object readResolve() { return INSTANCE; }
    }
    enum EnumConfig { INSTANCE }

    static void singleton() throws Exception {
        System.out.println("④ 복원한 것 == INSTANCE ? 그냥 싱글턴 " + (de(ser(Config.INSTANCE)) == Config.INSTANCE)
                + " · readResolve 붙인 싱글턴 " + (de(ser(SafeConfig.INSTANCE)) == SafeConfig.INSTANCE)
                + " · enum " + (de(ser(EnumConfig.INSTANCE)) == EnumConfig.INSTANCE));
    }

    // ⑤ 같은 스트림에 같은 객체를 두 번 쓰면 — 두 번째는 "앞의 그것" 표시만
    static void sameObjectTwice() throws Exception {
        List<String> cart = new ArrayList<>(List.of("사과"));
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int first, second;
        try (ObjectOutputStream out = new ObjectOutputStream(b)) {
            out.writeObject(cart); out.flush(); first = b.size();
            cart.add("배");                                       // 바꾸고 다시 씀
            out.writeObject(cart); out.flush(); second = b.size() - first;
            cart.add("감");
            out.reset();                                          // 기억을 지우고 씀
            out.writeObject(cart);
        }
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(b.toByteArray()))) {
            Object x = in.readObject(), y = in.readObject(), z = in.readObject();
            System.out.println("⑤ 첫 writeObject " + first + "바이트 · 고친 뒤 두 번째 " + second + "바이트 → 읽으면 " + x + ", " + y + " (같은 객체? " + (x == y) + ")"
                    + " · reset() 뒤 세 번째 → " + z);
        }
    }

    // ⑥ 역직렬화 필터 — 허용 목록과 한도
    static void filters() throws Exception {
        byte[] list = ser(new ArrayList<>(List.of(1, 2, 3)));
        byte[] arr = ser((Object) new int[1000]);
        byte[] acct = ser(new Account("lee", 5, "pw"));
        ObjectInputFilter allow = ObjectInputFilter.Config.createFilter("java.util.ArrayList;java.lang.Integer;java.lang.Number;java.lang.Object;!*");
        ObjectInputFilter limits = ObjectInputFilter.Config.createFilter("maxarray=100;maxdepth=10");
        System.out.println("⑥ 허용 목록 \"ArrayList;Integer;Number;Object;!*\": ArrayList<Integer> → " + filtered(list, allow) + " · Account → " + filtered(acct, allow)
                + "\n   한도 \"maxarray=100\": int[1000] → " + filtered(arr, limits));
    }

    static String filtered(byte[] bytes, ObjectInputFilter f) {
        try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            in.setObjectInputFilter(f);
            Object o = in.readObject();
            return o.getClass().getSimpleName() + " 읽음";
        } catch (InvalidClassException e) { return "InvalidClassException(" + e.getMessage() + ")"; }
        catch (Exception e) { return e.toString(); }
    }

    // ⑦ 크기와 속도 — 자바 직렬화 vs DataOutputStream vs 손으로 만든 JSON
    record Member(String name, int age, String email) implements Serializable {}

    static void sizeAndSpeed() throws Exception {
        List<Member> ms = new ArrayList<>();
        for (int i = 0; i < 100_000; i++) ms.add(new Member("user" + i, 20 + i % 50, "user" + i + "@example.com"));
        double[] best = {1e9, 1e9, 1e9, 1e9, 1e9, 1e9};
        int[] size = new int[3];
        for (int r = 0; r < 5; r++) {
            long t0 = System.nanoTime();
            byte[] js = ser(ms);
            long t1 = System.nanoTime();
            @SuppressWarnings("unchecked") List<Member> back = (List<Member>) de(js);
            long t2 = System.nanoTime();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            DataOutputStream d = new DataOutputStream(b);
            d.writeInt(ms.size());
            for (Member m : ms) { d.writeUTF(m.name()); d.writeInt(m.age()); d.writeUTF(m.email()); }
            byte[] ds = b.toByteArray();
            long t3 = System.nanoTime();
            DataInputStream di = new DataInputStream(new ByteArrayInputStream(ds));
            int n = di.readInt();
            List<Member> back2 = new ArrayList<>(n);
            for (int i = 0; i < n; i++) back2.add(new Member(di.readUTF(), di.readInt(), di.readUTF()));
            long t4 = System.nanoTime();
            StringBuilder sb = new StringBuilder("[");
            for (Member m : ms) sb.append("{\"name\":\"").append(m.name()).append("\",\"age\":").append(m.age()).append(",\"email\":\"").append(m.email()).append("\"},");
            sb.setCharAt(sb.length() - 1, ']');
            byte[] json = sb.toString().getBytes(StandardCharsets.UTF_8);
            long t5 = System.nanoTime();
            size[0] = js.length; size[1] = ds.length; size[2] = json.length;
            if (!back.equals(ms) || !back2.equals(ms)) throw new AssertionError();
            best[0] = Math.min(best[0], (t1 - t0) / 1e6); best[1] = Math.min(best[1], (t2 - t1) / 1e6);
            best[2] = Math.min(best[2], (t3 - t2) / 1e6); best[3] = Math.min(best[3], (t4 - t3) / 1e6);
            best[4] = Math.min(best[4], (t5 - t4) / 1e6);
        }
        System.out.printf("⑦ Member 10만 개: 자바 직렬화 %,d바이트(쓰기 %.0f ms · 읽기 %.0f ms) · DataOutputStream %,d바이트(%.0f · %.0f ms) · 손 JSON %,d바이트(쓰기 %.0f ms)%n",
                size[0], best[0], best[1], size[1], best[2], best[3], size[2], best[4]);
    }
}
