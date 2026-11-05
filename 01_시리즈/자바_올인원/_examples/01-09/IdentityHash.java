/**
 * 01-09 실습 2 — 참조, ==, 그리고 toString()의 @숫자
 * 실행: java IdentityHash.java
 */
public class IdentityHash {
    public static void main(String[] args) {
        Object a = new Object();
        Object b = a;                 // 위치표(참조)만 복사 — 객체는 하나
        Object c = new Object();      // 새 객체

        System.out.println("① a = " + a);
        System.out.println("   a.hashCode() 16진수 = " + Integer.toHexString(a.hashCode()));
        System.out.println("② a == b → " + (a == b) + "  (같은 객체를 가리켜요)");
        System.out.println("   a == c → " + (a == c) + " (다른 객체예요)");

        // ③ GC가 객체를 옮겨도 @숫자는 그대로예요 — 주소가 아니라는 증거
        String before = a.toString();
        for (int i = 0; i < 5; i++) {
            byte[][] garbage = new byte[2_000][];
            for (int k = 0; k < garbage.length; k++) garbage[k] = new byte[10_000];
            System.gc();
        }
        System.out.println("③ GC 여러 번 뒤 a = " + a + "  → 같은가? " + before.equals(a.toString()));

        // ④ String은 hashCode()를 내용으로 다시 정의해서, 내용이 같으면 @숫자 대신 내용이 보이고 hashCode도 같아요
        String s1 = new String("java"), s2 = new String("java");
        System.out.println("④ s1 == s2 → " + (s1 == s2) + ",  s1.equals(s2) → " + s1.equals(s2)
                + ",  hashCode 같음 → " + (s1.hashCode() == s2.hashCode())
                + ",  identityHashCode 같음 → " + (System.identityHashCode(s1) == System.identityHashCode(s2)));

        // ⑤ null 참조를 따라가면?
        String name = null;
        try {
            System.out.println(name.length());
        } catch (NullPointerException e) {
            System.out.println("⑤ " + e.getMessage());
        }
    }
}
