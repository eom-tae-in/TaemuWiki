package lab;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;

/** 받은 요청을 그대로 보여 주는 접수대. 8081번 */
class Desk {
    static volatile String last = "";

    static void open() throws IOException {
        var door = new ServerSocket(8081);
        var staff = Executors.newVirtualThreadPerTaskExecutor();
        staff.submit((Callable<Void>) () -> { while (true) { var s = door.accept(); staff.submit(() -> { serve(s); return null; }); } });
    }
    static void serve(Socket s) throws Exception {
        var in = new BufferedInputStream(s.getInputStream()); var out = s.getOutputStream();
        while (true) {
            var b = new StringBuilder(); int c; while ((c = in.read()) >= 0) { b.append((char) c); if (b.toString().endsWith("\r\n\r\n")) break; }
            if (c < 0) return; String q = b.toString(); last = q.strip();
            for (String l : q.split("\r\n")) if (l.toLowerCase().startsWith("content-length:")) in.readNBytes(Integer.parseInt(l.substring(15).strip()));
            String path = q.split(" ")[1], json = "{\"id\":123,\"name\":\"roadster\"}";
            String a = path.equals("/none") ? "HTTP/1.1 404 Not Found\r\n" : path.equals("/moved") ? "HTTP/1.1 302 Found\r\nLocation: /bikes/123\r\n" : "HTTP/1.1 200 OK\r\n";
            out.write((a + "Content-Type: application/json\r\nContent-Length: " + json.length() + "\r\n\r\n" + json).getBytes()); out.flush();
        }
    }
}
