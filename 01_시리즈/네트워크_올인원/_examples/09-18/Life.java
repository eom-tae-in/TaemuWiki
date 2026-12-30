import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** 연결 하나의 일생이에요. 인사 → 큰 주문서(도중에 패킷 하나를 잃어요) → 확인 → 종료.
 *  사용: Life server   또는   Life client <서버 IP> */
public class Life {
    static final int PORT = 9600, SIZE = 7_240;                 // 1,448바이트짜리 세그먼트 5개

    public static void main(String[] a) throws Exception {
        if (a[0].equals("server")) server(); else client(a[1]);
    }

    static void server() throws IOException {
        try (var listen = new ServerSocket(PORT)) {
            while (true) try (var s = listen.accept()) {
                s.setTcpNoDelay(true);
                var in = s.getInputStream(); var out = s.getOutputStream();
                in.readNBytes(5); out.write("READY\n".getBytes());              // 5바이트 인사에 6바이트로 답해요
                int got = in.readNBytes(SIZE).length;
                out.write(("OK " + got + "\n").getBytes());                     // "OK 7240\n" 은 8바이트예요
                while (in.read() >= 0) { }                                       // 상대의 FIN을 기다려요
            }
        }
    }

    static void client(String host) throws Exception {
        try (var s = new Socket(host, PORT)) {
            s.setTcpNoDelay(true);
            var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            s.getOutputStream().write("HELLO".getBytes());
            System.out.println("서버: " + in.readLine());
            loseNext();
            s.getOutputStream().write(new byte[SIZE]);
            System.out.println("서버: " + in.readLine());
            System.out.println("내 포트: " + s.getLocalPort());
        }
    }

    /** 회선(link)에 "다음 데이터 패킷 하나를 버려 줘"라고 부탁해요. */
    static void loseNext() throws IOException {
        try (var s = new Socket("172.28.60.2", 7777)) { s.getOutputStream().write("dropdata 1\n".getBytes()); s.shutdownOutput(); s.getInputStream().readAllBytes(); }
    }
}
