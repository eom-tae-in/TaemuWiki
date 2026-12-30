import java.net.*;

/** 한 번만 답하는 서버. 이 몇 줄이 커널에 무엇을 부탁하는지 strace로 봐요. */
class Hello {
    public static void main(String[] args) throws Exception {
        try (var door = new ServerSocket(8080); var guest = door.accept()) {
            byte[] b = new byte[1000]; int n = guest.getInputStream().read(b);
            guest.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nhi\n".getBytes());
            System.out.println(n + "바이트를 받았어요");
        }
    }
}
