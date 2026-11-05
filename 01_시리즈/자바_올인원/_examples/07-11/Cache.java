/** 박싱 캐시: 같은 값인데 ==가 다를 수 있어요 */
public class Cache {
    public static void main(String[] args) {
        Integer a = 127, b = 127;
        Integer c = 128, d = 128;
        System.out.println("① 127: a==b " + (a == b) + "   128: c==d " + (c == d) + "   c.equals(d) " + c.equals(d));
        System.out.println("② -128: " + (Integer.valueOf(-128) == Integer.valueOf(-128)) + "   -129: " + (Integer.valueOf(-129) == Integer.valueOf(-129)));

        Long l1 = 127L, l2 = 127L, l3 = 128L, l4 = 128L;
        Character ch1 = 'A', ch2 = 'A', k1 = '가', k2 = '가';
        Boolean t1 = true, t2 = Boolean.valueOf("TRUE");
        Double d1 = 1.0, d2 = 1.0;
        System.out.println("③ Long 127 " + (l1 == l2) + " / 128 " + (l3 == l4)
                + "   Character 'A' " + (ch1 == ch2) + " / '가' " + (k1 == k2)
                + "   Boolean " + (t1 == t2) + "   Double 1.0 " + (d1 == d2));

        // 기본형과 섞어 ==를 쓰면 언박싱해서 값으로 비교해요
        Integer big = 1000;
        System.out.println("④ Integer 1000 == int 1000 ? " + (big == 1000));

        // 캐시 상한은 JVM 옵션으로 늘릴 수 있어요: java -XX:AutoBoxCacheMax=1000 …
        System.out.println("⑤ Integer.valueOf(1000) == Integer.valueOf(1000) ? "
                + (Integer.valueOf(1000) == Integer.valueOf(1000)));
    }
}
