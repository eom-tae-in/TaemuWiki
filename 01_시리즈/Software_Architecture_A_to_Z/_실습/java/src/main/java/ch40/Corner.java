package ch40;

import static kit.Kit.*;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import kit.Proc;
import remote.RentalSide;
import remote.RewardServer;

/** FourCorners가 띄우는 프로그램. 반납을 다섯 번 해요. 세 번째 반납 때 보상이 고장 나요. */
public class Corner {
    static boolean separate; static String failure; static Proc server; static int crossed; static boolean broken;

    //#region ask
    /** 보상에 한 번 묻기. 한 프로그램이면 메서드 호출, 둘이면 HTTP예요. */
    static void askRewards(String what) throws Exception {
        if (!separate) { inside(what); return; }
        crossed++;
        var to = URI.create("http://127.0.0.1:" + server.port + "/ask");
        var r = RentalSide.HTTP.send(HttpRequest.newBuilder(to).build(),
                BodyHandlers.ofString());
        if (r.statusCode() != 200) throw new IllegalStateException("보상 오류");
    }
    /** 경계가 흐린 반납. 보상에 여섯 번 물어야 끝나요. */
    static void blurred() throws Exception {
        for (String what : new String[]{"정책", "대상", "지난 지급", "계산",
                "저장", "알림"}) askRewards(what);
        say("반납됨");
    }
    /** 경계가 또렷한 반납. 저장하고, 보상은 나중에 알려요. */
    static void clear() throws Exception {
        say("반납됨");
        try { askRewards("반납 알림"); } catch (Exception later) { }
    }
    //#endregion
    static void inside(String what) { if (broken && failure.equals("kill")) { System.out.flush(); Runtime.getRuntime().halt(137); } if (broken) throw new IllegalStateException("보상 오류"); }

    public static void main(String[] args) throws Exception {
        boolean isClear = args[0].equals("clear"); separate = args[1].equals("two"); failure = args[2];
        if (separate) server = new Proc(Broken.class);
        for (int i = 1; i <= 5; i++) {
            if (i == 3 && !failure.equals("none")) { broken = true; if (separate) { if (failure.equals("kill")) server.kill(); else RentalSide.HTTP.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port + "/break")).build(), BodyHandlers.ofString()); } }
            try { if (isClear) clear(); else blurred(); } catch (Exception e) { }
            if (i == 1) say("망 " + crossed);
        }
        if (server != null) server.kill();
    }

    /** 부르면 답하고, /break 뒤로는 오류만 내는 보상. */
    public static class Broken { static volatile boolean bad; public static void main(String[] a) throws Exception { var s = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0); s.createContext("/ask", x -> { x.sendResponseHeaders(bad ? 500 : 200, -1); x.close(); }); s.createContext("/break", x -> { bad = true; x.sendResponseHeaders(200, -1); x.close(); }); s.start(); System.out.println("PORT " + s.getAddress().getPort()); System.out.flush(); } }
}
