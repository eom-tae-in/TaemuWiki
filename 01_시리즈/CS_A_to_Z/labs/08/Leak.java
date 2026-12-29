import java.util.*;

/** 멱등 결과를 메모리에 쌓아요. 인자로 limit을 주면 그만큼만 남기고 오래된 것부터 버려요. */
public class Leak {
    record Result(String approvalId, byte[] body) {}
    static Map<String, Result> results;

    public static void main(String[] args) throws Exception {
        int limit = args.length > 0 ? Integer.parseInt(args[0]) : Integer.MAX_VALUE;
        results = new LinkedHashMap<>() {
            protected boolean removeEldestEntry(Map.Entry<String, Result> e) { return size() > limit; }
        };
        for (int i = 0; i < 100_000; i++) {
            results.put("U1:k" + i, new Result("R" + i, new byte[1_000]));
            if (i % 20 == 0) Thread.sleep(1);                      // 요청이 조금씩 들어오는 흉내
        }
        System.out.println("  끝까지 처리함");
    }
}
