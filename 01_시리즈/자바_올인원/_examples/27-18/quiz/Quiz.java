import java.lang.reflect.Field;
import java.nio.charset.Charset;
import java.util.Base64;

public class Quiz {
    public static void main(String[] args) {
        System.out.println(Charset.defaultCharset() + " " + "가".getBytes().length);

        String r;
        try {
            Field f = String.class.getDeclaredField("value");
            f.setAccessible(true);
            r = "opened";
        } catch (NoSuchFieldException | RuntimeException e) {
            r = e.getClass().getSimpleName();
        }
        System.out.println(r);

        String s;
        try { Class.forName("javax.xml.bind.DatatypeConverter"); s = "jaxb"; } catch (ClassNotFoundException e) { s = "no-jaxb"; }
        byte[] b = {(byte) 0xfb, (byte) 0xff};
        System.out.println(s + " " + Base64.getEncoder().encodeToString(b) + " " + Base64.getUrlEncoder().encodeToString(b));
    }
}
