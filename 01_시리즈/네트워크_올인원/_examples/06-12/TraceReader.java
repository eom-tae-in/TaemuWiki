import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** traceroute -n 의 결과를 읽어 홉마다 "어디쯤인지"와 "지연이 어디서 늘었는지"를 적어 줘요. 네트워크에 접속하지 않아요. */
public class TraceReader {
    record Range(String name, String prefix, int length) {
        boolean contains(int ip) {
            int mask = length == 0 ? 0 : -1 << (32 - length);
            return (ip & mask) == (toInt(prefix) & mask);
        }
    }

    // 위에서부터 확인하고, 아무 데도 안 맞으면 공인 주소로 봐요
    static final List<Range> RANGES = List.of(
            new Range("사설 주소. 집이나 회사, VPC 안", "10.0.0.0", 8),
            new Range("사설 주소. 집이나 회사, 실습망 안", "172.16.0.0", 12),
            new Range("사설 주소. 대부분 집 공유기", "192.168.0.0", 16),
            new Range("통신사 안의 공유 주소(CGNAT)", "100.64.0.0", 10));

    static final Pattern HOP = Pattern.compile("^\\s*(\\d+)\\s+(\\S+)(.*)$");
    static final Pattern MILLIS = Pattern.compile("([0-9.]+)\\s*ms");

    public static void main(String[] args) throws IOException {
        double before = 0;                                                  // 바로 앞에서 답한 홉의 가장 작은 지연
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            Matcher hop = HOP.matcher(line);
            if (!hop.matches()) continue;                                   // "traceroute to ..." 줄은 건너뛰어요
            String ip = hop.group(2);
            if (ip.equals("*")) {
                System.out.printf("%2s  %-15s  답이 없어요. 뒤의 홉이 답하면 고장이 아니에요%n", hop.group(1), "*");
                continue;
            }
            double best = MILLIS.matcher(hop.group(3)).results().mapToDouble(m -> Double.parseDouble(m.group(1))).min().orElse(0);
            double jump = best - before;
            System.out.printf("%2s  %-15s  %6.1f ms  %s%s%n", hop.group(1), ip, best, place(ip),
                    jump >= 5 ? String.format("  <- 앞보다 %.1f ms 늘었어요", jump) : "");
            before = best;
        }
    }

    static String place(String ip) {
        int value = toInt(ip);
        return RANGES.stream().filter(r -> r.contains(value)).map(Range::name).findFirst().orElse("공인 주소");
    }

    static int toInt(String ip) {
        int value = 0;
        for (String part : ip.split("\\.")) value = value << 8 | Integer.parseInt(part);
        return value;
    }
}
