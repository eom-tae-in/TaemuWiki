import java.net.*;
import java.nio.channels.spi.SelectorProvider;
import java.util.*;

/** 이 컴퓨터의 소켓은 어떤가요? 맥, 윈도우, 리눅스에서 같은 파일을 그대로 돌려 견줘요.  java Here.java */
class Here {
    public static void main(String[] args) throws Exception {
        System.out.println("운영체제     " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
        System.out.println("지켜보는 도구 " + SelectorProvider.provider().getClass().getSimpleName());
        int low = 65535, high = 0;
        for (int i = 0; i < 3000; i++) try (var s = new DatagramSocket()) { low = Math.min(low, s.getLocalPort()); high = Math.max(high, s.getLocalPort()); }
        System.out.println("임시 포트    " + low + "에서 " + high + " 사이(3,000번 받아 봤어요)");
        try (var door = new ServerSocket(0, 1_000_000, InetAddress.getLoopbackAddress())) {              // 줄을 아주 길게 부탁하고 아무도 안 데려가요
            var guests = new ArrayList<Socket>(); String end = "10,000명까지 안 찼어요";
            try { while (guests.size() < 10_000) { var g = new Socket(); guests.add(g); g.connect(door.getLocalSocketAddress(), 500); } }
            catch (Exception e) { end = guests.size() - 1 + "명까지, 그다음은 " + e.getMessage(); }
            System.out.println("받는 줄      " + end); for (var g : guests) g.close();
        }
        try { new Socket("127.0.0.1", 1); } catch (Exception e) { System.out.println("닫힌 문      " + e.getMessage()); }
    }
}
