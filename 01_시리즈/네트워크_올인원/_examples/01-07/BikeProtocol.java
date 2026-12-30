import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/**
 * 직접 만든 작은 프로토콜이에요. JDK 25에서 실행했어요.
 * 메시지: [버전 1바이트][종류 1바이트][본문 길이 2바이트, 빅 엔디언][본문 UTF-8]
 * 종류: 1 조회 요청, 2 정상 응답, 3 오류 응답. 본문은 최대 1024바이트예요.
 */
public class BikeProtocol {
    static final int VERSION = 1, GET = 1, OK = 2, ERROR = 3, MAX_BODY = 1024;

    record Message(int type, String body) {}

    static void write(Socket socket, int version, int type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        var out = new DataOutputStream(socket.getOutputStream());
        out.writeByte(version);
        out.writeByte(type);
        out.writeShort(bytes.length);
        out.write(bytes);
        out.flush();
    }

    static Message read(Socket socket) throws IOException {
        var in = new DataInputStream(socket.getInputStream());
        int version = in.readUnsignedByte();
        int type = in.readUnsignedByte();
        int length = in.readUnsignedShort();
        if (version != VERSION) throw new IOException("모르는 버전 " + version);
        if (length > MAX_BODY) throw new IOException("본문이 너무 길어요: " + length);
        return new Message(type, new String(in.readNBytes(length), StandardCharsets.UTF_8));
    }

    static void serve(ServerSocket door) {
        while (true) {
            try (Socket client = door.accept()) {
                client.setSoTimeout(1000);                    // 약속보다 덜 보내면 1초 뒤에 포기해요
                try {
                    Message request = read(client);
                    if (request.type() == GET && request.body().equals("123")) write(client, VERSION, OK, "대여 가능");
                    else write(client, VERSION, ERROR, "없는 자전거");
                } catch (EOFException e) {
                    System.out.println("서버: 메시지가 중간에 끝났어요");
                } catch (IOException e) {
                    System.out.println("서버: 거절 - " + e.getMessage());
                    write(client, VERSION, ERROR, e.getMessage());
                }
            } catch (IOException e) {
                System.out.println("서버: " + e);
            }
        }
    }

    static void ask(ServerSocket door, String label, int version, String id) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), door.getLocalPort()), 1000);
            write(socket, version, GET, id);
            Message response = read(socket);
            System.out.println(label + ": 종류 " + response.type() + ", 본문 \"" + response.body() + "\"");
        }
    }

    public static void main(String[] args) throws Exception {
        ServerSocket door = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().start(() -> serve(door));

        byte[] sample = {1, 1, 0, 3, '1', '2', '3'};
        System.out.println("요청 바이트: " + HexFormat.ofDelimiter(" ").formatHex(sample));
        ask(door, "약속대로", VERSION, "123");
        ask(door, "없는 번호", VERSION, "999");
        ask(door, "버전이 다름", 2, "123");

        try (Socket socket = new Socket()) {                  // 길이를 리틀 엔디언으로 잘못 보냄: 03 00 = 768
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), door.getLocalPort()), 1000);
            socket.getOutputStream().write(new byte[] {1, 1, 3, 0, '1', '2', '3'});
            Message response = read(socket);
            System.out.println("바이트 순서를 다르게 씀: 종류 " + response.type() + ", 본문 \"" + response.body() + "\"");
        }
    }
}
