/** StringBuilder의 버퍼는 어떻게 커질까 */
public class Capacity {
    public static void main(String[] args) {
        StringBuilder sb = new StringBuilder();
        System.out.println("① 처음 capacity=" + sb.capacity() + ", new StringBuilder(\"abc\").capacity()=" + new StringBuilder("abc").capacity());

        int last = sb.capacity();
        StringBuilder log = new StringBuilder("② 커지는 순간: ");
        for (int i = 1; i <= 1000; i++) {
            sb.append('x');
            if (sb.capacity() != last) {
                log.append(last).append("→").append(sb.capacity()).append("(length ").append(i).append(") ");
                last = sb.capacity();
            }
        }
        System.out.println(log);

        // 한 번에 많이 붙이면 "두 배+2"보다 필요한 크기가 크면 필요한 만큼
        StringBuilder big = new StringBuilder();
        big.append("y".repeat(100));
        System.out.println("③ 빈 빌더에 100글자 한 번에: capacity=" + big.capacity());

        // 미리 크기를 정하면 키우기·복사가 없어요
        StringBuilder sized = new StringBuilder(1000);
        for (int i = 0; i < 1000; i++) sized.append('x');
        System.out.println("④ new StringBuilder(1000): 끝까지 capacity=" + sized.capacity());

        // setLength(0)은 내용만 지우고 버퍼는 그대로
        sb.setLength(0);
        System.out.println("⑤ setLength(0) 뒤 length=" + sb.length() + ", capacity=" + sb.capacity());
        sb.trimToSize();
        System.out.println("⑥ trimToSize() 뒤 capacity=" + sb.capacity());
    }
}
