import java.net.InetAddress;

/** java Watch.java <이름> <초>    1초마다 주소를 찾아, 바뀔 때만 적어요 */
public class Watch {
    public static void main(String[] args) throws Exception {
        String last = "";
        for (int second = 0; second <= Integer.parseInt(args[1]); second++) {
            String now;
            try {
                now = InetAddress.getByName(args[0]).getHostAddress();
            } catch (java.net.UnknownHostException e) {
                now = "없는 이름";
            }
            if (!now.equals(last)) System.out.printf("%2d초  %s%n", second, now);
            last = now;
            Thread.sleep(1000);
        }
    }
}
