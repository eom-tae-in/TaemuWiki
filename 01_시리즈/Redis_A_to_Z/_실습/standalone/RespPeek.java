import java.io.InputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** redis-cli도 라이브러리도 없이, 바이트를 직접 보내고 돌아온 바이트를 그대로 봐요.
 *  java RespPeek.java 포트번호 */
public class RespPeek {
    public static void main(String[] args) throws Exception {
        try (var socket = new Socket("127.0.0.1", Integer.parseInt(args[0]))) {
            socket.setTcpNoDelay(true);
            // #region send
            send(socket, "SET 하나", "*3\r\n$3\r\nSET\r\n$3\r\nk17\r\n$11\r\n7:AVAILABLE\r\n");
            send(socket, "있는 키", "*2\r\n$3\r\nGET\r\n$3\r\nk17\r\n");
            send(socket, "없는 키", "*2\r\n$3\r\nGET\r\n$4\r\nnone\r\n");
            send(socket, "빈 문자열을 넣고 읽기",
                    "*3\r\n$3\r\nSET\r\n$5\r\nempty\r\n$0\r\n\r\n",
                    "*2\r\n$3\r\nGET\r\n$5\r\nempty\r\n");
            // #endregion
            send(socket, "숫자로 답하는 명령", "*2\r\n$6\r\nSTRLEN\r\n$3\r\nk17\r\n");
            send(socket, "한글 값", bytes("SET", "k", "가"), bytes("GET", "k"));
            send(socket, "틀린 명령", "*1\r\n$4\r\nNOPE\r\n");

            // 명령을 둘로 쪼개 보내도, 길이를 적어 뒀으니 서버는 나머지를 기다려요
            socket.getOutputStream().write("*2\r\n$3\r\nGE".getBytes());
            Thread.sleep(200);
            System.out.println("절반만 보냈을 때: 온 바이트 " + socket.getInputStream().available() + "개");
            send(socket, "나머지를 보낸 뒤", "T\r\n$3\r\nk17\r\n");

            send(socket, "RESP3으로 바꾼 뒤 없는 키", "*2\r\n$5\r\nHELLO\r\n$1\r\n3\r\n", "*2\r\n$3\r\nGET\r\n$4\r\nnone\r\n");
        }
    }

    static String bytes(String... parts) {
        var s = new StringBuilder("*" + parts.length + "\r\n");
        for (var p : parts) s.append("$").append(p.getBytes(StandardCharsets.UTF_8).length).append("\r\n").append(p).append("\r\n");
        return s.toString();
    }

    static void send(Socket socket, String what, String... frames) throws Exception {
        System.out.println("[" + what + "]");
        for (var f : frames) {
            socket.getOutputStream().write(f.getBytes(StandardCharsets.UTF_8));
            String back = read(socket.getInputStream());
            if (f.contains("HELLO")) continue;                  // 서버 소개는 길어서 넘겨요
            System.out.println("  보냄 " + show(f));
            System.out.println("  받음 " + show(back));
        }
    }
    static String read(InputStream in) throws Exception {
        long end = System.nanoTime() + 150_000_000L;            // 0.15초 동안 온 것을 모아요
        var out = new java.io.ByteArrayOutputStream();
        while (System.nanoTime() < end) { if (in.available() > 0) out.write(in.read()); else Thread.sleep(1); }
        return out.toString(StandardCharsets.UTF_8);
    }
    static String show(String s) { return s.replace("\r\n", "␍␊"); }
}
