import java.net.InetAddress;

/** 자바의 주소 검사 메서드가 안쪽 주소를 얼마나 알아보는지 봐요.  java Inside.java */
class Inside {
    public static void main(String[] a) throws Exception {
        for (String ip : new String[] {"10.0.20.30", "127.0.0.1", "169.254.169.254", "0.0.0.0", "100.64.0.1", "fd00::1", "::ffff:10.0.20.30"}) {
            InetAddress x = InetAddress.getByName(ip);
            boolean inside = x.isSiteLocalAddress() || x.isLoopbackAddress() || x.isLinkLocalAddress() || x.isAnyLocalAddress();
            System.out.println(ip + " → " + (inside ? "안쪽" : "바깥으로 봄"));
        }
    }
}
