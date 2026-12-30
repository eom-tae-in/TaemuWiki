import java.io.IOException;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** 파일 디스크립터가 바닥난 서버를 만들고, 그때 클라이언트에게 무엇이 보이는지 확인해요. */
public class FdServer {
    public static void main(String[] args) throws Exception {
        if (args.length > 0) { client(Integer.parseInt(args[0])); return; }
        System.out.println(Files.readAllLines(Path.of("/proc/self/limits")).stream().filter(l -> l.startsWith("Max open files")).findFirst().orElse(""));
        var held = new ArrayList<Socket>();
        try (var listener = new ServerSocket(8080, 200)) {
            for (int failed = 0; failed < 30; ) {
                try {
                    var s = listener.accept();
                    held.add(s);
                    s.getOutputStream().write("hello\n".getBytes());
                } catch (IOException e) {
                    if (failed++ == 0) System.out.printf("연결 %d개에서 accept 실패: %s%n", held.size(), e.getMessage());
                    Thread.sleep(500);                          // 쉬지 않으면 CPU를 100% 쓰며 같은 오류를 되풀이해요
                }
            }
        }
    }

    static void client(int count) throws Exception {
        int connected = 0, answered = 0;
        String reason = "";
        var held = new ArrayList<Socket>();
        for (int i = 0; i < count; i++) {
            var s = new Socket();
            held.add(s);
            try {
                s.connect(new InetSocketAddress("127.0.0.1", 8080), 500);
                connected++;
                s.setSoTimeout(100);
                if (s.getInputStream().read() == 'h') answered++;
            } catch (IOException e) { reason = e.toString(); }
        }
        System.out.printf("시도 %d, 연결 성공 %d, 응답 받음 %d, 마지막 실패: %s%n", count, connected, answered, reason);
        for (Socket s : held) s.close();
    }
}
