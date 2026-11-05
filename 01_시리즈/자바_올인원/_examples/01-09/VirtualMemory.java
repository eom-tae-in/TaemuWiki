import java.io.RandomAccessFile;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 01-09 실습 1 — 가상 메모리: "받아 둔 주소 공간"과 "실제로 쓰는 RAM"은 달라요
 * (숫자는 리눅스의 /proc/self/status에서 읽어요. macOS라면 맨 끝 안내를 보세요)
 * 실행: java VirtualMemory.java
 */
public class VirtualMemory {
    static void show(String when) throws Exception {
        Path status = Path.of("/proc/self/status");
        if (!Files.exists(status)) {
            System.out.println(when + " → (리눅스가 아니에요) 다른 터미널에서: ps -o rss=,vsz= -p " + ProcessHandle.current().pid());
            return;
        }
        long vsz = 0, rss = 0;
        for (String line : Files.readAllLines(status)) {
            if (line.startsWith("VmSize:")) vsz = Long.parseLong(line.replaceAll("\\D", ""));
            if (line.startsWith("VmRSS:"))  rss = Long.parseLong(line.replaceAll("\\D", ""));
        }
        System.out.printf("%-30s 가상 주소 공간 %,6d MB | 실제 RAM(RSS) %,5d MB%n", when, vsz / 1024, rss / 1024);
    }

    public static void main(String[] args) throws Exception {
        System.out.printf("최대 힙(-Xmx 기본값): %,d MB%n", Runtime.getRuntime().maxMemory() / 1024 / 1024);
        show("① 시작 직후");

        // 512MB짜리 빈 파일을 만들고, 통째로 메모리 주소에 연결(매핑)해요
        Path file = Files.createTempFile("vm-demo", ".bin");
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "rw")) {
            raf.setLength(512L * 1024 * 1024);
            MappedByteBuffer map = raf.getChannel().map(FileChannel.MapMode.READ_WRITE, 0, raf.length());
            show("② 512MB를 주소에 연결만 한 뒤");

            long sum = 0;
            for (int i = 0; i < map.capacity(); i += 4096) sum += map.get(i);   // 페이지(4KB)마다 한 바이트 읽기
            show("③ 페이지마다 한 번씩 읽은 뒤");
            System.out.println("(무시해도 되는 값: " + sum + ")");
        } finally {
            Files.deleteIfExists(file);
        }
        if (args.length > 0) Thread.sleep(60_000);      // macOS에서 ps로 볼 시간: java VirtualMemory.java wait
    }
}
