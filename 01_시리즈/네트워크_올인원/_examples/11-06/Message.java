import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** java Message.java <udp|https> <서버 IP> <이름>    DNS 질문을 손으로 만들어 보내요 */
public class Message {
    public static void main(String[] args) throws Exception {
        byte[] question = question(args[2]);
        System.out.println("질문 " + question.length + "바이트: " + HexFormat.of().formatHex(question));
        byte[] answer = args[0].equals("udp") ? udp(args[1], question) : https(args[1], question);
        System.out.println("답   " + answer.length + "바이트: " + HexFormat.of().formatHex(answer));
        int flags = (answer[2] & 0xff) << 8 | answer[3] & 0xff;
        System.out.printf("응답=%d 잘림=%d 코드=%d 답의 수=%d%n",
                flags >> 15, flags >> 9 & 1, flags & 0xf, (answer[6] & 0xff) << 8 | answer[7] & 0xff);
    }

    /** 헤더 12바이트 뒤에 이름, 종류(A=1), 클래스(IN=1)를 붙여요 */
    static byte[] question(String name) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var out = new DataOutputStream(bytes);
        out.writeShort(0);                       // 번호. DoH는 캐시를 위해 0을 써요
        out.writeShort(0x0100);                  // 깃발: 끝까지 찾아 주세요(RD)
        out.writeShort(1);                       // 질문 1개
        out.writeShort(0); out.writeShort(0); out.writeShort(0);
        for (String label : name.split("\\.")) {
            out.writeByte(label.length());
            out.write(label.getBytes(StandardCharsets.US_ASCII));
        }
        out.writeByte(0);                        // 이름의 끝
        out.writeShort(1); out.writeShort(1);
        return bytes.toByteArray();
    }

    static byte[] udp(String server, byte[] question) throws IOException {
        try (var socket = new DatagramSocket()) {
            socket.setSoTimeout(2000);
            socket.connect(InetAddress.getByName(server), 53);
            socket.send(new DatagramPacket(question, question.length));
            var box = new DatagramPacket(new byte[512], 512);
            socket.receive(box);
            return java.util.Arrays.copyOf(box.getData(), box.getLength());
        }
    }

    static byte[] https(String server, byte[] question) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("https://" + server + "/dns-query"))
                .header("Content-Type", "application/dns-message")
                .header("Accept", "application/dns-message")
                .POST(HttpRequest.BodyPublishers.ofByteArray(question)).build();
        var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
        System.out.println(response.version() + " " + response.statusCode() + " "
                + response.headers().firstValue("cache-control").orElse(""));
        return response.body();
    }
}
