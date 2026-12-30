import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;

/** 가만히 있는 연결과 읽지 않은 데이터가 쌓인 연결이 커널 메모리를 얼마나 쓰는지 재요. 사용: java ConnCost.java [연결 수] */
public class ConnCost {
    public static void main(String[] args) throws Exception {
        int n = args.length > 0 ? Integer.parseInt(args[0]) : 5_000;
        try (var listener = ServerSocketChannel.open().bind(new InetSocketAddress("127.0.0.1", 0))) {
            pairs(listener, 200).forEach(ConnCost::close);                 // 먼저 조금 열었다 닫아 준비 비용을 빼요
            long before = kernel();
            var all = pairs(listener, n);
            Thread.sleep(500);
            long idle = kernel();
            System.out.printf("연결 %,d개, 양쪽 소켓 %,d개%n", n, 2 * n);
            System.out.printf("가만히 있을 때        소켓 하나에 약 %.1fKB%n", (idle - before) / 1024.0 / (2 * n));
            for (int i = 0; i < all.size(); i += 2) {                       // 클라이언트가 보내고, 서버는 읽지 않아요
                all.get(i).configureBlocking(false);
                all.get(i).write(ByteBuffer.allocate(32 * 1024));
            }
            Thread.sleep(500);
            System.out.printf("32KB씩 안 읽고 쌓이면  연결 하나에 약 %.1fKB가 더 필요해요%n", (kernel() - idle) / 1024.0 / n);
            all.forEach(ConnCost::close);
        }
    }

    static List<SocketChannel> pairs(ServerSocketChannel listener, int n) throws Exception {
        var all = new ArrayList<SocketChannel>();
        for (int i = 0; i < n; i++) { all.add(SocketChannel.open(listener.getLocalAddress())); all.add(listener.accept()); }
        return all;
    }

    /** 커널의 작은 객체(소켓, 파일)가 쓰는 메모리와 TCP 버퍼가 쓰는 메모리의 합. 시스템 전체의 값이에요. */
    static long kernel() throws Exception {
        long bytes = 0;
        for (String line : Files.readAllLines(Path.of("/proc/meminfo")))
            if (line.startsWith("Slab:")) bytes += Long.parseLong(line.replaceAll("\\D", "")) * 1024;
        for (String line : Files.readAllLines(Path.of("/proc/net/sockstat")))
            if (line.startsWith("TCP:")) bytes += Long.parseLong(line.replaceAll(".* mem ", "").trim()) * 4096;   // 4KB 쪽의 수
        return bytes;
    }

    static void close(SocketChannel c) { try { c.close(); } catch (java.io.IOException ignored) { } }
}
