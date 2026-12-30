import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** Jaeger에서 추적을 읽어 나무와 시간으로 보여 줘요.  java Tree.java 서비스 [last|count] */
class Tree {
    record Span(String trace, String id, String parent, String name, String service, long start, long end) {}

    public static void main(String[] a) throws Exception {
        var now = Instant.now();
        var url = "http://jaeger:16686/api/v3/traces?query.search_depth=1000&query.service_name=" + a[0]
                + "&query.start_time_min=" + now.minus(Duration.ofHours(1)) + "&query.start_time_max=" + now.plusSeconds(60);
        var body = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString()).body();
        // 답은 OTLP라는 정해진 모양의 JSON이에요. 서비스 이름이 먼저, 그 서비스의 스팬들이 뒤에 나와요
        var m = Pattern.compile("\"service\\.name\",\"value\":\\{\"stringValue\":\"([^\"]+)\"|\"traceId\":\"(\\w+)\",\"spanId\":\"(\\w+)\"(?:,\"parentSpanId\":\"(\\w*)\")?.*?\"name\":\"([^\"]*)\".*?\"startTimeUnixNano\":\"(\\d+)\",\"endTimeUnixNano\":\"(\\d+)\"").matcher(body);
        String service = ""; var spans = new ArrayList<Span>();
        while (m.find()) if (m.group(1) != null) service = m.group(1);
            else spans.add(new Span(m.group(2), m.group(3), m.group(4) == null ? "" : m.group(4), m.group(5), service, Long.parseLong(m.group(6)) / 1000, Long.parseLong(m.group(7)) / 1000));
        var traces = spans.stream().collect(Collectors.groupingBy(Span::trace));
        if (a.length > 1 && a[1].equals("count")) { System.out.println("Jaeger에 남은 추적: " + traces.size() + "개"); return; }
        var last = traces.values().stream().max(Comparator.comparingLong(t -> t.stream().mapToLong(Span::start).min().orElse(0))).orElseThrow();
        long zero = last.stream().mapToLong(Span::start).min().orElse(0);
        System.out.println("추적 번호 " + last.getFirst().trace + ", 스팬 " + last.size() + "개");
        for (var s : last) if (last.stream().noneMatch(p -> p.id.equals(s.parent))) print(last, s, 0, zero);
    }
    static void print(List<Span> all, Span s, int depth, long zero) {
        System.out.printf("%4d~%4dms  %s%s  %s%n", (s.start - zero) / 1000, (s.end - zero) / 1000, "  ".repeat(depth), s.service, s.name);
        all.stream().filter(c -> c.parent.equals(s.id)).sorted(Comparator.comparingLong(Span::start)).forEach(c -> print(all, c, depth + 1, zero));
    }
}
