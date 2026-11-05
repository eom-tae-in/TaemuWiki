import java.io.StringReader;
import java.util.Properties;

/** 12-12 퀴즈 2 확인: Properties 파일 문법과 Hashtable 함정 */
public class Quiz {
    public static void main(String[] args) throws Exception {
        Properties p = new Properties();
        p.load(new StringReader("a = 1 \nb=C:\\new\nc\n"));
        p.put("d", 4);
        System.out.println("[" + p.getProperty("a") + "] " + p.getProperty("b").length() + " [" + p.getProperty("c") + "] "
                + p.getProperty("d") + " " + p.size());
    }
}
