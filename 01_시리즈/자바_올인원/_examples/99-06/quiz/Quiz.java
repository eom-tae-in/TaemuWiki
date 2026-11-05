import java.net.URI;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Quiz {
    public static void main(String[] args) {
        URI u = URI.create("https://docs.oracle.com/javase/specs/jls/se25/html/jls-17.html#jls-17.4.5");
        System.out.println(u.getHost() + " " + u.getPath().replaceAll(".*/", "") + " " + u.getFragment());

        Runtime.Version v = Runtime.Version.parse("25.0.4.1+1-LTS");
        System.out.println(v.feature() + " " + v.interim() + " " + v.update() + " " + v.patch() + " "
                + v.build().orElse(-1) + " " + v.optional().orElse("-") + " " + v.pre().orElse("-"));

        System.out.println((Runtime.Version.parse("21.0.12").compareTo(Runtime.Version.parse("21.0.9")) > 0)
                + " " + ("21.0.12".compareTo("21.0.9") > 0));

        Matcher m = Pattern.compile("JEP\\s?(\\d+): (.+)").matcher("JEP 444: Virtual Threads");
        System.out.println(m.matches() ? m.group(1) + " " + m.group(2).length() : "none");
    }
}
