import java.net.*;

/** 07-09: NPTv6(RFC 6296)의 /48 접두사 변환이에요. 접두사를 바꾸면서 체크섬의 합은 그대로 두어요. */
public class Nptv6 {
    public static void main(String[] args) throws Exception {
        String inside = "fd01:203:405::", outside = "2001:db8:1::";
        for (String host : new String[] {"fd01:203:405:1::1234", "fd01:203:405:2::1234", "fd01:203:405:1::abcd"}) {
            int[] in = words(host);
            int[] out = translate(in, words(inside), words(outside));
            int[] back = translate(out, words(outside), words(inside));
            System.out.printf("%s -> %s -> %s%n  합 %04x = %04x%n", host, text(out), text(back), sum(in, 8), sum(out, 8));
        }
    }

    /** 앞의 48비트(워드 3개)를 새 접두사로 바꾸고, 그 차이를 네 번째 워드(서브넷 자리)에 더해 상쇄해요. */
    static int[] translate(int[] address, int[] from, int[] to) {
        int adjustment = add(sum(from, 3), ~sum(to, 3) & 0xffff);        // 옛 접두사의 합 - 새 접두사의 합
        int[] result = address.clone();
        System.arraycopy(to, 0, result, 0, 3);
        result[3] = add(address[3], adjustment);
        if (result[3] == 0xffff) result[3] = 0;                          // 1의 보수에서 0과 ffff는 같은 값이에요
        return result;
    }

    static int add(int a, int b) { int s = a + b; return (s & 0xffff) + (s >>> 16); }      // 1의 보수 덧셈: 넘친 자리를 다시 더해요
    static int sum(int[] w, int count) { int s = 0; for (int i = 0; i < count; i++) s = add(s, w[i]); return s; }
    static int[] words(String s) throws UnknownHostException {
        byte[] b = InetAddress.getByName(s).getAddress();
        int[] w = new int[8];
        for (int i = 0; i < 8; i++) w[i] = (b[2 * i] & 0xff) << 8 | (b[2 * i + 1] & 0xff);
        return w;
    }
    static String text(int[] w) throws UnknownHostException {
        byte[] b = new byte[16];
        for (int i = 0; i < 8; i++) { b[2 * i] = (byte) (w[i] >>> 8); b[2 * i + 1] = (byte) w[i]; }
        return InetAddress.getByAddress(b).getHostAddress().replaceFirst("(:0)+:", "::");
    }
}
