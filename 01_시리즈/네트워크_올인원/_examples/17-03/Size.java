import java.net.*;

/** 버퍼 크기를 정하면 커널은 얼마로 잡을까요 */
class Size {
    public static void main(String[] args) throws Exception {
        try (var door = new ServerSocket(8080); var s = new Socket("127.0.0.1", 8080)) {
            System.out.println("안 정함       " + s.getSendBufferSize() + " / " + s.getReceiveBufferSize());
            s.setSendBufferSize(100_000); s.setReceiveBufferSize(100_000);
            System.out.println("100,000으로   " + s.getSendBufferSize() + " / " + s.getReceiveBufferSize());
        }
    }
}
