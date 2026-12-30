import java.io.*; import java.net.*; import java.util.*; import java.util.concurrent.*; import java.util.concurrent.atomic.*;

/** 같은 요청을 여러 번 보내고 걸린 시간의 분포를 보여 줘요. 주소 포트 길 n=1000 c=20 new=yes(요청마다 새 연결) */
public class Dist {
    public static void main(String[] a) throws Exception {
        String host = a[0], path = a[2]; int port = Integer.parseInt(a[1]), n = 1000, c = 20; boolean fresh = false;
        for (String s : Arrays.copyOfRange(a, 3, a.length)) { String v = s.substring(s.indexOf('=') + 1);
            if (s.startsWith("n=")) n = Integer.parseInt(v); if (s.startsWith("c=")) c = Integer.parseInt(v); if (s.startsWith("new=")) fresh = v.equals("yes"); }
        List<Double> ms = Collections.synchronizedList(new ArrayList<>()); AtomicInteger left = new AtomicInteger(n), bad = new AtomicInteger(); final boolean each = fresh;
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < c; i++) pool.submit(() -> {
                Socket s = null;
                while (left.getAndDecrement() > 0) {
                    long t = System.nanoTime();
                    try {
                        if (s == null) { s = new Socket(); s.setTcpNoDelay(true); s.connect(new InetSocketAddress(host, port), 10_000); s.setSoTimeout(30_000); }
                        s.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\n\r\n").getBytes()); read(s.getInputStream());
                        ms.add((System.nanoTime() - t) / 1e6);
                        if (each) { s.close(); s = null; }
                    } catch (IOException e) { bad.incrementAndGet(); s = null; }
                }
                return null; });
        }
        Collections.sort(ms); int[] cut = {100, 200, 400, 900, 1500, Integer.MAX_VALUE}, got = new int[cut.length];
        for (double m : ms) for (int i = 0; i < cut.length; i++) if (m < cut[i]) { got[i]++; break; }
        System.out.printf("P50 %.0fms  P99 %.0fms  가장 느림 %.0fms  실패 %d%n", ms.get(ms.size() / 2), ms.get((int) Math.ceil(ms.size() * 0.99) - 1), ms.getLast(), bad.get());
        for (int i = 0; i < cut.length; i++) System.out.printf("%s %d개%n", i == cut.length - 1 ? "1500ms부터" : cut[i] + "ms까지", got[i]);
    }
    static void read(InputStream in) throws IOException {
        int len = 0; StringBuilder line = new StringBuilder();
        for (int b; (b = in.read()) >= 0; ) { if (b != '\n') { line.append((char) b); continue; }
            String l = line.toString().trim(); line.setLength(0);
            if (l.isEmpty()) { if (in.readNBytes(len).length < len) throw new EOFException("본문이 끊김"); return; }
            if (l.toLowerCase().startsWith("content-length:")) len = Integer.parseInt(l.substring(15).trim()); }
        throw new EOFException("답 없이 닫힘");
    }
}
