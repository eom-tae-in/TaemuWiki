import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** 받은 줄을 그대로 돌려주는 서버예요. 실행: java EchoServer.java 9000 (JDK 25에서 실행했어요) */
public class EchoServer {
    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 9000;
        try (ServerSocket server = new ServerSocket()) {
            server.bind(new InetSocketAddress("127.0.0.1", port));
            System.out.println("PID " + ProcessHandle.current().pid() + "가 " + server.getLocalSocketAddress() + "에서 기다려요");
            while (true) {
                try (Socket client = server.accept()) {
                    System.out.println("손님: " + client.getRemoteSocketAddress());
                    var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
                    String line = in.readLine();
                    if (line != null) {
                        client.getOutputStream().write(("echo " + line + "\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }
}
