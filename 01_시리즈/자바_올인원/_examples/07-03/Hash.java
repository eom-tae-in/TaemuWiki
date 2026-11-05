/** hashCode()는 처음 한 번만 계산하고 저장해 둬요 */
public class Hash {
    public static void main(String[] args) {
        String big = "가".repeat(1) + "a".repeat(20_000_000);    // 2천만 글자(UTF16)

        for (int i = 1; i <= 3; i++) {
            long t0 = System.nanoTime();
            int h = big.hashCode();
            long t1 = System.nanoTime();
            System.out.printf("%d번째 hashCode() = %d  (%,d ns)%n", i, h, t1 - t0);
        }

        // 같은 내용이라도 "다른 객체"면 캐시가 따로예요
        String copy = new String(big.toCharArray());
        long t0 = System.nanoTime(); copy.hashCode(); long t1 = System.nanoTime();
        System.out.printf("복사본의 첫 hashCode()  (%,d ns)%n", t1 - t0);

        // 해시가 진짜로 0인 문자열 — hashIsZero가 없으면 매번 다시 계산했을 거예요
        System.out.println("\"\".hashCode() = " + "".hashCode());
        System.out.println("\"f5a5a608\".hashCode() = " + "f5a5a608".hashCode());
        String zero = "f5a5a608".repeat(2_500_000);              // 해시 0인 조각을 이어 붙이면 전체 해시도 0
        for (int i = 1; i <= 2; i++) {
            long a = System.nanoTime(); int h = zero.hashCode(); long b = System.nanoTime();
            System.out.printf("해시 0인 2천만 글자, %d번째 hashCode() = %d  (%,d ns)%n", i, h, b - a);
        }

        // 공식: s[0]*31^(n-1) + s[1]*31^(n-2) + ... + s[n-1]  (int 오버플로 허용)
        String s = "Ab";
        System.out.println("\"Ab\" = " + s.hashCode() + ", 직접 계산 = " + ('A' * 31 + 'b')
                + ", \"BC\" = " + "BC".hashCode() + "  ← 충돌!");
    }
}
