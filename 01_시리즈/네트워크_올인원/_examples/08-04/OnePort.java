import java.io.IOException;
import java.net.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;

/** 포트 하나로 연결을 몇 개까지 받는지 직접 세요. 사용: java OnePort.java [연결 수] [출발지 IP 수] */
public class OnePort {
    public static void main(String[] args) throws Exception {
        int total = args.length > 0 ? Integer.parseInt(args[0]) : 5_000;
        int sources = args.length > 1 ? Integer.parseInt(args[1]) : 1;
        var held = new ArrayList<SocketChannel>();                             // 연결을 닫지 않고 붙잡아 둬요
        var clients = new HashSet<SocketAddress>();
        var serverPorts = new HashSet<Integer>();
        try (var listener = ServerSocketChannel.open()) {
            listener.bind(new InetSocketAddress("127.0.0.1", 8080));
            try {
                for (int i = 0; i < total; i++) {
                    var client = SocketChannel.open();
                    held.add(client);
                    if (sources > 1) client.bind(new InetSocketAddress("127.0.0." + (1 + i % sources), 0));   // 출발지 IP를 번갈아 써요
                    client.connect(listener.getLocalAddress());
                    var server = listener.accept();
                    held.add(server);
                    clients.add(client.getLocalAddress());
                    serverPorts.add(((InetSocketAddress) server.getLocalAddress()).getPort());
                }
            } catch (IOException e) {
                System.out.println("멈춘 이유: " + e);
            }
            System.out.printf("출발지 IP %d개 -> 연결 %,d개. 서버가 쓴 포트 %s, 서로 다른 클라이언트 주소 %,d개%n",
                    sources, clients.size(), serverPorts, clients.size());
            var fd = Path.of("/proc/self/fd");
            if (Files.isDirectory(fd)) try (var list = Files.list(fd)) { System.out.printf("이 프로세스가 연 파일 %,d개%n", list.count()); }
        } finally {
            for (var c : held) c.close();
        }
    }
}
