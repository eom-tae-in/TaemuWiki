import java.io.*;
import java.util.Arrays;

/** 12-02 퀴즈 1·2 확인 */
public class Quiz {
    public static void main(String[] args) throws IOException {
        InputStream in = new ByteArrayInputStream(new byte[]{10, -1, 20});
        int count = 0;
        byte b;
        while ((b = (byte) in.read()) != -1) count++;
        System.out.println("퀴즈 1: " + count);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(300);
        out.write(new byte[]{1, 2, 3}, 1, 2);
        System.out.println("퀴즈 2: " + Arrays.toString(out.toByteArray()) + " " + out.size());
    }
}
