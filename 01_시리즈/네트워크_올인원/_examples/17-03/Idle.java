import java.net.*;
import java.nio.file.*;
import java.util.*;

/** 놀고 있는 연결은 버퍼 메모리를 얼마나 쓸까요? 연결 5,000개를 열고, 10,000바이트씩 보낸 뒤와 견줘요 */
class Idle {
    static void look(String when) throws Exception {
        Thread.sleep(500);
        for (String l : Files.readAllLines(Path.of("/proc/net/sockstat")))
            if (l.startsWith("TCP:")) System.out.printf("%-24s 버퍼가 쓰는 메모리 %,dKB%n", when, Long.parseLong(l.replaceAll(".*mem ", "")) * 4);
    }
    public static void main(String[] args) throws Exception {
        var door = new ServerSocket(8080, 6000); var both = new ArrayList<Socket>();
        look("연결 없음");
        for (int i = 0; i < 5000; i++) { both.add(new Socket("127.0.0.1", 8080)); both.add(door.accept()); }
        look("연결 5,000개, 조용함");
        for (int i = 0; i < both.size(); i += 2) both.get(i).getOutputStream().write(new byte[10_000]);
        look("10,000바이트씩, 안 읽음");
        for (int i = 1; i < both.size(); i += 2) both.get(i).getInputStream().readNBytes(10_000);
        look("모두 읽은 뒤");
    }
}
