import java.net.URI;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;

/** 여러 서버에 붙은 손님들을 흉내 내요.  java Talk.java meet|delay|gap|rooms|crowd */
public class Talk {
    static final HttpClient http = HttpClient.newHttpClient();
    static class Guest implements WebSocket.Listener {
        final String name; final BlockingQueue<String> heard = new LinkedBlockingQueue<>(); final WebSocket line; final StringBuilder half = new StringBuilder(); final String server;
        Guest(String name, int port, String room) throws Exception {
            this.name = name; line = http.newWebSocketBuilder().buildAsync(URI.create("ws://localhost:" + port + "/chat?room=" + room), this).get(); server = heard.poll(5, TimeUnit.SECONDS); }
        @Override public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) { half.append(data); if (last) { heard.add(half.toString()); half.setLength(0); } ws.request(1); return null; }
        void say(String text) { line.sendText(text, true).join(); }
        String next(int ms) throws Exception { return heard.poll(ms, TimeUnit.MILLISECONDS); }
        void bye() { line.abort(); }
    }
    static String state(int port) throws Exception { return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/state")).build(), HttpResponse.BodyHandlers.ofString()).body().strip(); }

    static int heard(int port) throws Exception { return Integer.parseInt(state(port).replaceAll(".* (\\d+)개", "$1")); }

    public static void main(String[] a) throws Exception {
        switch (a[0]) {
            case "meet" -> {                                                            // 같은 방, 다른 서버
                var mina = new Guest("mina", 8081, "7"); var boss = new Guest("boss", 8081, "7"); var jun = new Guest("jun", 8082, "7"); Thread.sleep(1000);
                mina.say("mina: 안녕하세요");
                for (var g : List.of(mina, boss, jun)) System.out.printf("%s(%s): %s%n", g.name, g.server, Objects.requireNonNullElse(g.next(1500), "못 받음"));
            }
            case "delay" -> {                                                           // 다른 서버를 거치면 얼마나 늦나
                var mina = new Guest("mina", 8081, "7"); var jun = new Guest("jun", 8082, "7"); Thread.sleep(1000);
                for (int warm = 0; warm < 2; warm++) {
                    long[] took = new long[2000];
                    for (int i = 0; i < took.length; i++) { long t = System.nanoTime(); mina.say("글 " + i); jun.next(3000); took[i] = System.nanoTime() - t; }
                    Arrays.sort(took); if (warm == 1) System.out.printf("다른 서버의 손님에게: 가운데값 %.2fms, 99%% %.2fms%n", took[1000] / 1e6, took[1980] / 1e6);
                }
            }
            case "gap" -> {                                                             // 0.05초마다 번호를 보내요. 그동안 밖에서 길을 끊어 봐요
                var mina = new Guest("mina", 8081, "7"); var jun = new Guest("jun", 8082, "7"); Thread.sleep(1000); int n = 200;
                System.out.println("보내기 시작"); for (int i = 1; i <= n; i++) { mina.say("" + i); Thread.sleep(50); }
                var got = new TreeSet<Integer>(); int all = 0; for (String t; (t = jun.next(3000)) != null; all++) got.add(Integer.parseInt(t));
                var lost = new ArrayList<Integer>(); for (int i = 1; i <= n; i++) if (!got.contains(i)) lost.add(i);
                System.out.printf("%d개 보냄, %d개 받음(겹친 것 %d개), 빠진 것 %d개%s%n", n, got.size(), all - got.size(), lost.size(), lost.isEmpty() ? "" : ": " + lost.getFirst() + "번부터 " + lost.getLast() + "번 사이");
            }
            case "rooms" -> {                                                           // 방 100개. 홀수 방은 A, 짝수 방은 B에 모여 있어요
                var guests = new ArrayList<Guest>(); for (int r = 1; r <= 100; r++) for (int k = 0; k < 2; k++) guests.add(new Guest("g", r % 2 == 1 ? 8081 : 8082, "" + r));
                Thread.sleep(1500); int a0 = heard(8081), b0 = heard(8082); for (int i = 0; i < guests.size(); i += 2) guests.get(i).say("hi"); Thread.sleep(1500);
                System.out.printf("방 100개에 한 마디씩 하는 동안 A가 받은 글 %d개, B가 받은 글 %d개%n", heard(8081) - a0, heard(8082) - b0); for (var g : guests) g.bye();
            }
            case "crowd" -> {                                                           // 앞의 nginx로 손님 n명
                var guests = new ArrayList<Guest>(); for (int i = 0; i < Integer.parseInt(a[1]); i++) guests.add(new Guest("g", 8090, "" + i));
                var count = new TreeMap<String, Integer>(); for (var g : guests) count.merge(g.server, 1, Integer::sum); System.out.println("붙은 곳: " + count);
                Thread.sleep(a.length > 2 ? Integer.parseInt(a[2]) * 1000L : 500);
            }
        }
        System.exit(0);
    }
}
