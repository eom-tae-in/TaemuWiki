/** MAC 주소의 첫 바이트에 숨은 두 비트를 읽어요. */
public class MacInfo {
    public static void main(String[] args) {
        String[] samples = args.length > 0 ? args : new String[]{
                "00:00:5e:00:53:10", "02:42:ac:11:00:02", "da:a1:19:3b:7c:02",
                "ff:ff:ff:ff:ff:ff", "01:00:5e:00:00:fb", "33:33:00:00:00:01"};
        System.out.printf("%-19s %-10s %-12s %s%n", "MAC", "첫 바이트", "받는 쪽", "정한 쪽");
        for (String mac : samples) {
            int first = Integer.parseInt(mac.substring(0, 2), 16);
            String bits = String.format("%8s", Integer.toBinaryString(first)).replace(' ', '0');
            String who = mac.equalsIgnoreCase("ff:ff:ff:ff:ff:ff") ? "모두" : (first & 1) == 1 ? "그룹" : "하나";
            String origin = (first & 2) == 0 ? "IEEE가 배정" : "직접 정함(로컬)";
            System.out.printf("%-19s %-10s %-12s %s%n", mac, bits, who, origin);
        }
    }
}
