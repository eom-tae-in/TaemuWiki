import java.io.*;
import java.net.*;

/** TCP가 주는 것과 주지 않는 것을 확인해요. 사용: java ByteStream.java server | client <서버 IP> */
public class ByteStream {
    public static void main(String[] args) throws Exception {
        if (args[0].equals("server")) server(); else client(args[1]);
    }

    static void server() throws Exception {
        try (var listener = new ServerSocket(9100)) {
            try (var s = listener.accept()) {                                 // 1. 천천히 읽는 손님
                Thread.sleep(500);
                var in = s.getInputStream();
                var buf = new byte[1024];
                for (int n; (n = in.read(buf)) > 0; ) System.out.println("read 한 번에 " + n + "바이트: " + new String(buf, 0, n));
            }
            try (var s = listener.accept()) {                                 // 2. 받기만 하고 읽지 않고 끝내요
                Thread.sleep(1000);
                System.out.println("읽지 않은 " + s.getInputStream().available() + "바이트를 두고 프로그램이 끝나요");
            }
        }
    }

    static void client(String host) throws Exception {
        try (var s = new Socket(host, 9100)) {
            for (String part : new String[]{"주문1;", "주문2;", "주문3;"}) { s.getOutputStream().write(part.getBytes()); Thread.sleep(50); }
        }
        Thread.sleep(1500);
        try (var s = new Socket(host, 9100)) {
            s.getOutputStream().write("결제 요청".getBytes());
            System.out.println("write 성공. 서버의 프로그램이 읽었다는 뜻은 아니에요");
            Thread.sleep(1500);
            try { System.out.println("응답: " + s.getInputStream().read()); } catch (IOException e) { System.out.println("응답을 기다리다: " + e.getMessage()); }
        }
    }
}
