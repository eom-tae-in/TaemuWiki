import java.io.StringReader;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

/** 17-07 실험용 "작은 서비스" — 시작 때 설정 XML·정규식·날짜·스트림·스레드 풀을 준비하고(init), 요청을 처리(handle)해요. */
public class App {
    record Order(String id, String item, String region, int qty, double price, LocalDate date) {}
    static final Logger LOG = Logger.getLogger("app");
    static Map<String, String> config;
    static Pattern line;
    static ExecutorService pool;
    static String data;

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("hello")) { System.out.println("hello"); return; }
        long t0 = System.nanoTime();
        init();
        long t1 = System.nanoTime();
        int n = args.length > 0 ? Integer.parseInt(args[0]) : 0;
        StringBuilder req = new StringBuilder();
        long acc = 0;
        for (int r = 0; r < n; r++) {
            long s = System.nanoTime();
            acc += handle(r);
            req.append(String.format(" %.2f", (System.nanoTime() - s) / 1e6));
        }
        pool.shutdown();
        System.out.printf("INIT %.1f REQ%s ACC %d%n", (t1 - t0) / 1e6, req, acc % 1000);
    }

    static void init() throws Exception {
        String xml = "<config><db url='jdbc:x://db:5432/app' pool='8'/><cache ttl='60' size='10000'/>"
                + "<feature name='discount' on='true'/><feature name='beta' on='false'/></config>";
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        config = new HashMap<>();
        NodeList all = doc.getDocumentElement().getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Element e = (Element) all.item(i);
            NamedNodeMap at = e.getAttributes();
            for (int k = 0; k < at.getLength(); k++) config.put(e.getTagName() + "." + at.item(k).getNodeName(), at.item(k).getNodeValue());
        }
        line = Pattern.compile("^(O\\d+),([a-z]+\\d*),(\\w+),(\\d+),(\\d+\\.\\d{2}),(\\d{4}-\\d{2}-\\d{2})$");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        StringBuilder sb = new StringBuilder();
        String[] regions = { "seoul", "busan", "daegu", "incheon" };
        for (int i = 0; i < 3000; i++)
            sb.append(String.format("O%d,item%d,%s,%d,%.2f,%s%n", i, i % 50, regions[i % 4], i % 7 + 1, (i * 37 % 1000) / 10.0, LocalDate.of(2026, 1, 1).plusDays(i % 300).format(f)));
        data = sb.toString();
        pool = Executors.newFixedThreadPool(2);
        CompletableFuture.supplyAsync(() -> config.size(), pool).thenApply(x -> x * 2).get();
        LOG.fine("config " + config);
    }

    static long handle(int r) {
        List<Order> orders = new ArrayList<>();
        for (String s : data.split("\n")) {
            var m = line.matcher(s);
            if (m.matches()) orders.add(new Order(m.group(1), m.group(2), m.group(3), Integer.parseInt(m.group(4)), Double.parseDouble(m.group(5)), LocalDate.parse(m.group(6))));
        }
        Map<String, Double> byRegion = orders.stream().collect(Collectors.groupingBy(Order::region, TreeMap::new, Collectors.summingDouble(o -> o.qty() * o.price())));
        List<String> top = orders.stream().sorted(Comparator.comparingDouble((Order o) -> o.qty() * o.price()).reversed()).limit(5).map(Order::id).toList();
        String report = String.format("%d %s %s", r, byRegion, top);
        return report.length() + orders.size();
    }
}
