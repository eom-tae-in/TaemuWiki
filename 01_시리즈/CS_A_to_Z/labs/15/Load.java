import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 정한 시간 동안 정한 수의 손님이 쉬지 않고 요청해요. 요청마다 새로 연결해서 Pod에 고르게 퍼지게 해요. */
public class Load {
    public static void main(String[] args) throws Exception {
        System.setProperty("http.keepAlive", "false");
        String url = args[0]; int users = Integer.parseInt(args[1]), seconds = Integer.parseInt(args[2]);
        long end = System.nanoTime() + seconds * 1_000_000_000L;
        ConcurrentHashMap<String, LongAdder> results = new ConcurrentHashMap<>();
        List<Long> times = Collections.synchronizedList(new ArrayList<>());
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < users; i++) pool.submit(() -> {
                while (System.nanoTime() < end) {
                    long t = System.nanoTime(); String r;
                    try {
                        HttpURLConnection c = (HttpURLConnection) URI.create(url).toURL().openConnection();
                        c.setConnectTimeout(5000); c.setReadTimeout(5000);
                        r = "" + c.getResponseCode();
                        if (c.getResponseCode() < 400) {
                            c.getInputStream().readAllBytes(); long now = System.nanoTime();
                            if (now < end) times.add((now - t) / 1000);            // 정한 시간 안에 끝난 것만 세요
                        }
                    } catch (Exception e) { r = e.getClass().getSimpleName(); Thread.sleep(20); }
                    results.computeIfAbsent(r, k -> new LongAdder()).increment();
                }
                return null;
            });
        }
        Collections.sort(times);
        System.out.printf("초당 %,d건, 중앙값 %dms, p99 %dms, 결과 %s%n", times.size() / seconds,
            times.isEmpty() ? 0 : times.get(times.size() / 2) / 1000, times.isEmpty() ? 0 : times.get(times.size() * 99 / 100) / 1000, new TreeMap<>(results));
    }
}
