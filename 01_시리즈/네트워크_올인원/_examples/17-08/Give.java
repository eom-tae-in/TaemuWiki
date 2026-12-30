import java.net.*;
import java.nio.channels.*;
import java.nio.file.*;

/** 자바에서 파일을 소켓으로 보내는 방법들. transferTo가 리눅스의 sendfile을 불러요.  Give.java 파일 */
class Give {
    static long cpu() { return ProcessHandle.current().info().totalCpuDuration().get().toMillis(); }

    static void copy(Path file, Socket guest, int size) throws Exception {
        try (var in = Files.newInputStream(file)) {
            byte[] b = new byte[size]; int n;
            while ((n = in.read(b)) > 0) guest.getOutputStream().write(b, 0, n);
        }
    }
    static void transfer(Path file, SocketChannel guest) throws Exception {
        try (var in = FileChannel.open(file)) {
            for (long at = 0; at < in.size(); ) at += in.transferTo(at, in.size() - at, guest);      // 한 번에 다 못 보낼 수 있어서 되풀이해요
        }
    }
    public static void main(String[] args) throws Exception {
        var door = ServerSocketChannel.open().bind(new InetSocketAddress(8080)); Path file = Path.of(args[0]);
        for (int round = 0; round < 4; round++) for (int size : new int[]{8192, 65536, 0}) {
            var sink = new ProcessBuilder("nc", "-d", "127.0.0.1", "8080").redirectOutput(ProcessBuilder.Redirect.DISCARD).start();   // 받아서 버리는 다른 프로세스
            try (var guest = door.accept()) {
                long cpu = cpu(); if (size > 0) copy(file, guest.socket(), size); else transfer(file, guest);
                if (round > 0) System.out.printf("%-14s 자바가 쓴 CPU %,4dms%n", size > 0 ? size / 1024 + "KB씩 복사" : "transferTo", cpu() - cpu);   // 몸 푸는 첫 바퀴는 빼요
            }
            sink.destroy();
        }
    }
}
