import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

/** 연결과 전송이 성공해도 상대 프로그램은 아무것도 안 했을 수 있어요. */
public class Acked {
    public static void main(String[] args) throws Exception {
        // region acked
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            Socket client = new Socket();
            client.connect(server.getLocalSocketAddress(), 1000);         // 서버는 accept()를 부른 적이 없어요
            System.out.println("[1] connect 성공");
            client.getOutputStream().write("승인해 주세요".getBytes(StandardCharsets.UTF_8));
            System.out.println("[2] write 성공. 서버 프로그램은 아직 accept도 안 했어요");
            Thread.sleep(200);
            System.out.println("[3] 커널이 본 것: " + unacked(client.getLocalPort()));

            client.setSoTimeout(500);
            try { client.getInputStream().read(); }
            catch (SocketTimeoutException e) { System.out.println("[4] 0.5초 동안 답이 없음: " + e.getMessage() + ". 서버가 했는지 안 했는지 알 수 없어요"); }

            try (Socket accepted = server.accept()) {                     // 이제야 프로그램이 읽어요
                byte[] buf = new byte[100];
                int n = accepted.getInputStream().read(buf);
                System.out.println("[5] 한참 뒤 서버가 읽은 것: " + new String(buf, 0, n, StandardCharsets.UTF_8) + ". 포기한 요청도 나중에 처리돼요");
            }
            client.close();
        }
        // endregion
        System.out.println();
        stream();
    }

    // region stream
    /** TCP는 바이트의 흐름이에요. 두 번 보낸 것이 한 번에 올 수도, 한 번 보낸 것이 나뉘어 올 수도 있어요. */
    static void stream() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
             Socket client = new Socket(server.getInetAddress(), server.getLocalPort());
             Socket peer = server.accept()) {
            client.setTcpNoDelay(true);
            client.getOutputStream().write("B17".getBytes());
            client.getOutputStream().write("B18".getBytes());
            Thread.sleep(100);
            byte[] buf = new byte[100];
            int n = peer.getInputStream().read(buf);
            System.out.println("보낸 것: \"B17\", \"B18\" 두 번   읽은 것: \"" + new String(buf, 0, n) + "\" 한 번");

            DataOutputStream out = new DataOutputStream(client.getOutputStream());
            for (String s : new String[]{"B17", "B18"}) { out.writeInt(s.length()); out.writeBytes(s); }   // 길이를 앞에 붙여요
            DataInputStream in = new DataInputStream(peer.getInputStream());
            for (int i = 0; i < 2; i++) { byte[] m = new byte[in.readInt()]; in.readFully(m); System.out.println("길이를 앞에 붙이면: \"" + new String(m) + "\""); }
        }
    }
    // endregion

    /** 상대 커널이 아직 확인해 주지 않은 바이트 수를 /proc에서 읽어요. */
    static String unacked(int port) throws IOException {
        String hex = String.format(":%04X", port);
        for (String f : new String[]{"/proc/net/tcp6", "/proc/net/tcp"}) {
            if (!java.nio.file.Files.exists(java.nio.file.Path.of(f))) continue;
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of(f))) {
                String[] c = line.trim().split("\\s+");
                if (c[1].endsWith(hex)) return "보냈지만 확인받지 못한 바이트 " + Integer.parseInt(c[4].split(":")[0], 16) + ". 상대 커널이 모두 받았다고 확인함";
            }
        }
        return "이 운영체제에서는 볼 수 없어요";
    }
}
