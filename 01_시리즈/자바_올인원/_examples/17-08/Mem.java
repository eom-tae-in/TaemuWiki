import java.nio.file.*;

/** 17-08 기준선 측정용 — hello만 하거나 NativeApp을 돌린 뒤 자기 최대 RSS(VmHWM)를 찍어요. */
public class Mem {
    public static void main(String[] a) throws Exception {
        if (a[0].equals("app")) NativeApp.main(new String[0]);
        else System.out.println("hello");
        String hwm = Files.readAllLines(Path.of("/proc/self/status")).stream().filter(l -> l.startsWith("VmHWM")).findFirst().orElse("?");
        System.out.println("RSS_KIB " + hwm.replaceAll("\\D+", ""));
    }
}
