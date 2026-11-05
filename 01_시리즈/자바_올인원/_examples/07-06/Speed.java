/** 한 스레드에서만 쓸 때 StringBuffer의 동기화 비용 (대략적 비교, JMH 아님)
 *  local  : 메서드 안에서만 쓰는 버퍼 → JIT이 락을 지울 수 있음(탈출 분석)
 *  shared : static 필드에 둔 버퍼   → 다른 스레드가 볼 수 있으니 락이 남음 */
public class Speed {
    static StringBuilder sharedBuilder;
    static StringBuffer sharedBuffer;

    static long localBuilder() { StringBuilder sb = new StringBuilder(); for (int i = 0; i < 20_000_000; i++) sb.append('x'); return sb.length(); }
    static long localBuffer()  { StringBuffer sb = new StringBuffer();   for (int i = 0; i < 20_000_000; i++) sb.append('x'); return sb.length(); }
    static long sharedBuilder() { sharedBuilder = new StringBuilder(); for (int i = 0; i < 20_000_000; i++) sharedBuilder.append('x'); return sharedBuilder.length(); }
    static long sharedBuffer()  { sharedBuffer = new StringBuffer();   for (int i = 0; i < 20_000_000; i++) sharedBuffer.append('x'); return sharedBuffer.length(); }

    static long time(java.util.function.LongSupplier s) { long t0 = System.nanoTime(); s.getAsLong(); return (System.nanoTime() - t0) / 1_000_000; }

    public static void main(String[] args) {
        for (int round = 1; round <= 5; round++) {
            System.out.printf("%d회차  local: Builder %4d ms / Buffer %4d ms   shared: Builder %4d ms / Buffer %4d ms%n", round,
                    time(Speed::localBuilder), time(Speed::localBuffer), time(Speed::sharedBuilder), time(Speed::sharedBuffer));
        }
    }
}
