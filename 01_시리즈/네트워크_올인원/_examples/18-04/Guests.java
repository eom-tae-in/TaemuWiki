import java.net.Socket;

/** 손님 50명이 같은 자리에서 멈춰 있어요.  Guests.java idle|head|body|read [더 머무는 ms] */
class Guests {
    public static void main(String[] args) throws Exception {
        String what = args[0]; var s = new Socket[50];
        String text = switch (what) {
            case "idle" -> "GET /who HTTP/1.1\r\nHost: a\r\n\r\n";                                        // 답을 받고 연결만 열어 둬요
            case "head" -> "POST /upload HTTP/1.1\r\nHost: a\r\nX-Half: ";                                // 헤더를 쓰다 말아요
            case "body" -> "POST /upload HTTP/1.1\r\nHost: a\r\nContent-Length: 1000\r\n\r\nhalf";        // 본문을 쓰다 말아요
            default     -> "GET /big?mb=20 HTTP/1.1\r\nHost: a\r\n\r\n"; };                               // 큰 답을 부탁하고 안 읽어요
        for (int i = 0; i < 50; i++) { s[i] = new Socket("127.0.0.1", 8080); s[i].getOutputStream().write(text.getBytes()); if (what.equals("idle")) s[i].getInputStream().read(new byte[500]); }
        Thread.sleep(1000);
        try (var w = new Socket("127.0.0.1", 9000)) { w.getOutputStream().write("GET / HTTP/1.0\r\n\r\n".getBytes()); String r = new String(w.getInputStream().readAllBytes()); System.out.println(what + "  " + r.substring(r.indexOf("\r\n\r\n") + 4).strip()); }
        if (args.length > 1) Thread.sleep(Integer.parseInt(args[1]));                                      // jstack을 볼 틈
        System.exit(0);
    }
}
