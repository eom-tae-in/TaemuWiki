import java.lang.ref.Cleaner;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class Quiz {
    public static void main(String[] args) {
        String s = "가a";
        System.out.println(Charset.defaultCharset() + " " + s.getBytes(StandardCharsets.UTF_8).length + " "
                + s.getBytes(StandardCharsets.UTF_16).length + " " + s.length());

        Locale ko = Locale.of("ko", "KR");
        Map<String, Integer> m = HashMap.newHashMap(2);
        m.put("a", 1);
        System.out.println(ko.toLanguageTag() + " " + ko.getDisplayCountry(Locale.ENGLISH) + " " + m);

        Cleaner cleaner = Cleaner.create();
        int[] runs = {0};
        Object resource = new Object();
        Cleaner.Cleanable c = cleaner.register(resource, () -> runs[0]++);
        c.clean();
        c.clean();
        System.out.println(runs[0] + " " + (Runtime.version().feature() >= 18));
    }
}
