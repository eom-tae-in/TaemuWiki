import java.net.InetAddress;
import java.util.Arrays;

/** java Lookup.java <이름> ...    이름마다 주소를 찾는 데 걸린 시간을 재요 */
public class Lookup {
    public static void main(String[] names) {
        for (String name : names) {
            long start = System.nanoTime();
            String result;
            try {
                result = Arrays.toString(InetAddress.getAllByName(name));
            } catch (java.net.UnknownHostException e) {
                result = "못 찾았어요";
            }
            System.out.printf("%5dms  %s%n", (System.nanoTime() - start) / 1_000_000, result);
        }
    }
}
