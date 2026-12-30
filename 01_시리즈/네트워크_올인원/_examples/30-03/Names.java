import java.net.*;

/** 자바가 이름을 어떻게 읽나. java Names.java "이름" "이름 " uri=http://pay_api.example.com/ */
class Names {
    public static void main(String[] a) {
        for (String x : a) {
            if (x.startsWith("uri=")) { System.out.println(x.substring(4) + "의 getHost(): " + URI.create(x.substring(4)).getHost()); continue; }
            try { System.out.println("[" + x + "] " + InetAddress.getByName(x).getHostAddress()); }
            catch (UnknownHostException e) { System.out.println("[" + x + "] " + e); }
        }
    }
}
