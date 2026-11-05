import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;

/** 12-04 퀴즈 1·2 확인 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Path f = Path.of("q.txt");
        FileWriter fw = new FileWriter(f.toFile(), StandardCharsets.UTF_8);
        BufferedWriter bw = new BufferedWriter(fw);
        bw.write("abc");
        fw.close();
        String r;
        try { bw.close(); r = "정상"; } catch (IOException e) { r = e.getClass().getSimpleName() + "(" + e.getMessage() + ")"; }
        System.out.println("퀴즈 1: " + r + " " + Files.size(f));
        Files.delete(f);

        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(b);
        d.writeShort(258);
        d.writeBoolean(true);
        d.writeChar('A');
        System.out.println("퀴즈 2: " + Arrays.toString(b.toByteArray()) + " " + d.size());
    }
}
