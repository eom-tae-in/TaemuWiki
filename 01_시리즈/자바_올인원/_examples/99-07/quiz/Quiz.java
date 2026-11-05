import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class Quiz {
    public static void main(String[] args) throws Exception {
        String svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1200 600'><title>GC</title>"
                + "<g font-size='11'><text y='590'>⑦ 끝<tspan font-size='9'>!</tspan></text></g></svg>";
        Document d = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new ByteArrayInputStream(svg.getBytes(StandardCharsets.UTF_8)));
        Element text = (Element) d.getElementsByTagName("text").item(0);
        System.out.println("[" + text.getAttribute("font-size") + "] " + text.getTextContent() + " " + d.getElementsByTagName("*").getLength());

        char c = text.getTextContent().charAt(0);
        System.out.println(Character.isDigit(c) + " " + Character.getNumericValue(c) + " " + (c - '①' + 1));

        double scale = 800.0 / 1200;
        System.out.printf("%.2f %.2f%n", 11 * scale, 9 * scale);

        Matcher m = Pattern.compile("animation:\\s*\\w+\\s+([\\d.]+)s")
                .matcher(".a{animation:k0 20.5s ease} .b{animation: none} .c{animation:k1 .5s linear}");
        double sum = 0;
        while (m.find()) { System.out.print(m.group(1) + " "); sum += Double.parseDouble(m.group(1)); }
        System.out.println(sum);
    }
}
