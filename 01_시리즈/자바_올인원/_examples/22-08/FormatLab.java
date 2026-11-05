import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.rmi.*;
import java.rmi.registry.*;
import java.rmi.server.UnicastRemoteObject;
import java.time.Instant;
import java.util.*;
import javax.xml.parsers.*;
import javax.xml.stream.*;
import javax.xml.xpath.*;
import org.w3c.dom.Document;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.google.gson.Gson;

/**
 * 22-08 데이터 포맷과 원격 호출 — 실습
 *   ① Jackson 2.16: 레코드 직렬화, java.time 모듈, 모르는 필드, 큰 정수와 소수   ② Jackson의 원리: 토큰 흐름, 속성 찾기, ObjectMapper 재사용
 *   ③ Gson 2.13과 다른 점   ④ Protobuf 바이너리 형식을 손으로: varint, 태그, 크기 비교, 모르는 필드 건너뛰기
 *   ⑤ XML: DOM + XPath, StAX, DOCTYPE 막기   ⑥ RMI: 원격 객체 = 동적 프록시 + 자바 직렬화
 * 실행: java -cp "<jackson-core·databind·annotations·datatype-jsr310 2.16.1>:<gson 2.13.1>" -Dstdout.encoding=UTF-8 FormatLab.java
 */
public class FormatLab {
    public record Order(long id, String item, int qty, BigDecimal price, Instant at, List<String> tags) implements Serializable {}

    public static void main(String[] args) throws Exception {
        Order order = new Order(9007199254740993L, "자바 책", 2, new BigDecimal("19.90"), Instant.parse("2026-10-29T10:15:30Z"), List.of("book", "gift"));
        jackson(order);
        internals();
        gson(order);
        protobuf(order);
        xml();
        rmi();
    }

    // ① ------------------------------------------------------------------
    static void jackson(Order order) throws Exception {
        System.out.println("① Jackson 2.16 — " + com.fasterxml.jackson.databind.cfg.PackageVersion.VERSION);
        ObjectMapper plain = new ObjectMapper();
        try { plain.writeValueAsString(order); }
        catch (JsonProcessingException e) { System.out.println("  java.time 모듈 없이 Instant → " + e.getClass().getSimpleName() + ": " + e.getOriginalMessage().split("\\(")[0].trim()); }

        ObjectMapper om = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        String json = om.writeValueAsString(order);
        System.out.println("  직렬화 → " + json + " (" + json.getBytes(StandardCharsets.UTF_8).length + "바이트)");
        Order back = om.readValue(json, Order.class);
        System.out.println("  다시 읽기 → equals=" + back.equals(order));

        String newer = json.replace("}", ",\"coupon\":\"WELCOME\"}");
        try { om.readValue(newer, Order.class); }
        catch (JsonProcessingException e) { System.out.println("  새 필드 coupon이 붙은 JSON → " + e.getClass().getSimpleName() + " (2.x 기본: 모르는 필드면 실패)"); }
        Order tolerant = om.copy().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).readValue(newer, Order.class);
        System.out.println("  FAIL_ON_UNKNOWN_PROPERTIES 끄면 → 읽힘, qty=" + tolerant.qty());

        Order partial = om.readValue("{\"id\":1,\"item\":\"펜\"}", Order.class);
        System.out.println("  빠진 필드 → qty=" + partial.qty() + ", price=" + partial.price() + ", tags=" + partial.tags() + "  (기본형은 0, 참조형은 null)");

        JsonNode tree = om.readTree("{\"price\":0.1,\"big\":12345678901234567890.123456789}");
        System.out.println("  트리로 읽은 소수: price=" + tree.get("price").getClass().getSimpleName() + " " + tree.get("price") + ", big=" + tree.get("big"));
        JsonNode exact = om.copy().enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).readTree("{\"big\":12345678901234567890.123456789}");
        System.out.println("  USE_BIG_DECIMAL_FOR_FLOATS → big=" + exact.get("big") + " (" + exact.get("big").getClass().getSimpleName() + ")");
        System.out.println("  id 9007199254740993을 자바스크립트처럼 double로 읽으면 → " + (long) (double) order.id() + "  (2^53을 넘는 정수는 문자열로 보내요)");
    }

    // ② ------------------------------------------------------------------
    public static class Member {
        private String name = "kim";
        private boolean active = true;
        private String password = "secret";
        public int age = 30;
        public String getName() { return name; }
        public boolean isActive() { return active; }
        public String getGreeting() { return "안녕 " + name; }
        void setPassword(String p) { password = p; }
    }

    static void internals() throws Exception {
        System.out.println("\n② Jackson의 원리");
        JsonParser p = new JsonFactory().createParser("{\"id\":7,\"tags\":[\"a\",\"b\"],\"ok\":true}");
        List<String> tokens = new ArrayList<>();
        JsonToken t;
        while ((t = p.nextToken()) != null) tokens.add(t.name() + (t == JsonToken.FIELD_NAME || t.isScalarValue() ? "(" + p.getText() + ")" : ""));
        System.out.println("  스트리밍 파서의 토큰: " + tokens);

        ObjectMapper om = new ObjectMapper();
        System.out.println("  Member → " + om.writeValueAsString(new Member()) + "  (getter·is·public 필드로 속성을 찾음, private이고 getter 없는 password는 빠짐)");
        BeanDescription bd = om.getSerializationConfig().introspect(om.constructType(Member.class));
        List<String> props = new ArrayList<>();
        bd.findProperties().forEach(pr -> props.add(pr.getName()));
        System.out.println("  찾은 속성들: " + props);

        Order o = new Order(1, "펜", 1, BigDecimal.ONE, Instant.EPOCH, List.of());
        ObjectMapper shared = new ObjectMapper().registerModule(new JavaTimeModule());
        shared.writeValueAsString(o);
        long t0 = System.nanoTime();
        for (int i = 0; i < 2000; i++) shared.writeValueAsString(o);
        long sharedNs = System.nanoTime() - t0;
        t0 = System.nanoTime();
        for (int i = 0; i < 2000; i++) new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(o);
        long freshNs = System.nanoTime() - t0;
        System.out.printf("  2000번 직렬화: ObjectMapper 하나 공유 %.0f ms vs 매번 새로 %.0f ms (%.0f배)%n", sharedNs / 1e6, freshNs / 1e6, (double) freshNs / sharedNs);
    }

    // ③ ------------------------------------------------------------------
    record Simple(String name, Integer qty, String memo) {}

    static void gson(Order order) {
        System.out.println("\n③ Gson 2.13과 비교");
        Gson g = new Gson();
        System.out.println("  null 필드: Gson → " + g.toJson(new Simple("펜", 1, null)) + "   Jackson → " + jsonOf(new Simple("펜", 1, null)));
        try { g.toJson(order); }
        catch (RuntimeException e) { System.out.println("  Instant 그대로 → " + e.getClass().getSimpleName() + ": " + e.getMessage().lines().findFirst().orElse("").replaceAll("\\s+See .*", "")); }
        Simple s = g.fromJson("{\"name\":\"펜\",\"qty\":3,\"unknown\":1}", Simple.class);
        System.out.println("  모르는 필드 → 조용히 무시: " + s);
    }

    static String jsonOf(Object o) { try { return new ObjectMapper().writeValueAsString(o); } catch (JsonProcessingException e) { throw new RuntimeException(e); } }

    // ④ ------------------------------------------------------------------
    static void protobuf(Order order) throws Exception {
        System.out.println("\n④ Protobuf 바이너리 형식을 손으로 (message Order { int64 id=1; string item=2; int32 qty=3; string price=4; int64 at_seconds=5; repeated string tags=6; })");
        System.out.println("  varint(1) = " + hex(varint(1)) + ", varint(300) = " + hex(varint(300)) + ", varint(-1) = " + hex(varint(-1)) + " (10바이트!), zigzag(-1) = " + hex(varint(zigzag(-1))));
        ByteArrayOutputStream pb = new ByteArrayOutputStream();
        field(pb, 1, 0, varint(order.id()));
        field(pb, 2, 2, lenDelim(order.item().getBytes(StandardCharsets.UTF_8)));
        field(pb, 3, 0, varint(order.qty()));
        field(pb, 4, 2, lenDelim(order.price().toPlainString().getBytes(StandardCharsets.UTF_8)));
        field(pb, 5, 0, varint(order.at().getEpochSecond()));
        for (String tag : order.tags()) field(pb, 6, 2, lenDelim(tag.getBytes(StandardCharsets.UTF_8)));
        byte[] proto = pb.toByteArray();
        System.out.println("  Protobuf " + proto.length + "바이트: " + hex(proto));
        ObjectMapper om = new ObjectMapper().registerModule(new JavaTimeModule()).disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        int jsonLen = om.writeValueAsBytes(order).length;
        ByteArrayOutputStream jbos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(jbos)) { oos.writeObject(order); }
        System.out.println("  같은 주문: JSON " + jsonLen + "바이트, Protobuf " + proto.length + "바이트, 자바 직렬화 " + jbos.size() + "바이트");
        System.out.println("  옛 스키마(필드 1~3만 앎)로 읽기 → " + decodeOld(proto) + "  (모르는 번호는 와이어 타입만 보고 건너뜀)");
    }

    static byte[] varint(long v) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        while ((v & ~0x7FL) != 0) { o.write((int) ((v & 0x7F) | 0x80)); v >>>= 7; }
        o.write((int) v);
        return o.toByteArray();
    }
    static long zigzag(long n) { return (n << 1) ^ (n >> 63); }
    static byte[] lenDelim(byte[] b) { ByteArrayOutputStream o = new ByteArrayOutputStream(); o.writeBytes(varint(b.length)); o.writeBytes(b); return o.toByteArray(); }
    static void field(ByteArrayOutputStream o, int no, int wire, byte[] payload) { o.writeBytes(varint(((long) no << 3) | wire)); o.writeBytes(payload); }
    static String hex(byte[] b) { return HexFormat.ofDelimiter(" ").formatHex(b); }

    static String decodeOld(byte[] b) {
        Map<String, Object> known = new LinkedHashMap<>();
        List<Integer> skipped = new ArrayList<>();
        int[] pos = { 0 };
        while (pos[0] < b.length) {
            long key = readVarint(b, pos);
            int no = (int) (key >>> 3), wire = (int) (key & 7);
            if (wire == 0) { long v = readVarint(b, pos); if (no == 1) known.put("id", v); else if (no == 3) known.put("qty", v); else skipped.add(no); }
            else if (wire == 2) { int len = (int) readVarint(b, pos); String s = new String(b, pos[0], len, StandardCharsets.UTF_8); pos[0] += len; if (no == 2) known.put("item", s); else skipped.add(no); }
        }
        return known + ", 건너뛴 필드 번호 " + skipped;
    }
    static long readVarint(byte[] b, int[] pos) { long r = 0; int shift = 0; byte x; do { x = b[pos[0]++]; r |= (long) (x & 0x7F) << shift; shift += 7; } while ((x & 0x80) != 0); return r; }

    // ⑤ ------------------------------------------------------------------
    static void xml() throws Exception {
        System.out.println("\n⑤ XML (JDK 내장 JAXP)");
        String doc = "<order id=\"7\"><item qty=\"2\">자바 책</item><item qty=\"1\">펜</item></order>";
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        Document d = f.newDocumentBuilder().parse(new ByteArrayInputStream(doc.getBytes(StandardCharsets.UTF_8)));
        XPath xp = XPathFactory.newInstance().newXPath();
        System.out.println("  DOM + XPath: id=" + xp.evaluate("/order/@id", d) + ", 품목 수=" + xp.evaluate("count(//item)", d) + ", 수량 합=" + xp.evaluate("sum(//item/@qty)", d));
        XMLStreamReader r = XMLInputFactory.newInstance().createXMLStreamReader(new StringReader(doc));
        List<String> ev = new ArrayList<>();
        while (r.hasNext()) {
            int e = r.next();
            if (e == XMLStreamConstants.START_ELEMENT) ev.add("시작 " + r.getLocalName());
            else if (e == XMLStreamConstants.CHARACTERS) ev.add("글자 " + r.getText());
            else if (e == XMLStreamConstants.END_ELEMENT) ev.add("끝 " + r.getLocalName());
        }
        System.out.println("  StAX(당겨 읽기) 이벤트: " + ev);
        String withDoctype = "<?xml version=\"1.0\"?><!DOCTYPE order><order id=\"1\"/>";
        DocumentBuilderFactory safe = DocumentBuilderFactory.newInstance();
        safe.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        DocumentBuilder sb = safe.newDocumentBuilder();
        sb.setErrorHandler(null);
        try { sb.parse(new ByteArrayInputStream(withDoctype.getBytes(StandardCharsets.UTF_8))); System.out.println("  DOCTYPE 금지 설정 → 통과?!"); }
        catch (org.xml.sax.SAXParseException e) { System.out.println("  DOCTYPE 금지 설정 + DOCTYPE 있는 문서 → SAXParseException: " + e.getMessage()); }
    }

    // ⑥ ------------------------------------------------------------------
    public interface OrderService extends Remote {
        String place(Cart cart) throws RemoteException;
    }
    public static class Cart implements Serializable {
        public final List<String> items = new ArrayList<>();
        public String status = "새 장바구니";
    }
    public static class OrderServiceImpl implements OrderService {
        public String place(Cart cart) {
            cart.status = "서버가 바꿈";
            return "주문 완료: " + cart.items + " (서버 스레드 " + Thread.currentThread().getName().replaceAll("-\\d+.*", "") + ")";
        }
    }

    static void rmi() throws Exception {
        System.out.println("\n⑥ RMI — 자바끼리의 원격 호출(1997)");
        Registry registry = LocateRegistry.createRegistry(freePort());
        OrderServiceImpl impl = new OrderServiceImpl();
        OrderService exported = (OrderService) UnicastRemoteObject.exportObject(impl, 0);
        registry.rebind("orders", exported);
        OrderService stub = (OrderService) registry.lookup("orders");
        System.out.println("  찾아온 객체의 클래스 = " + stub.getClass().getSimpleName().replaceAll("\\d+", "N") + ", 프록시? " + java.lang.reflect.Proxy.isProxyClass(stub.getClass())
                + ", 처리기 = " + java.lang.reflect.Proxy.getInvocationHandler(stub).getClass().getSimpleName());
        Cart cart = new Cart();
        cart.items.add("자바 책");
        System.out.println("  호출 결과 = " + stub.place(cart));
        System.out.println("  호출 뒤 내 장바구니 상태 = " + cart.status + "  ← 인자는 직렬화된 복사본이라 서버의 변경이 안 돌아와요");
        UnicastRemoteObject.unexportObject(impl, true);
        UnicastRemoteObject.unexportObject(registry, true);
    }

    static int freePort() throws IOException { try (java.net.ServerSocket s = new java.net.ServerSocket(0)) { return s.getLocalPort(); } }
}
