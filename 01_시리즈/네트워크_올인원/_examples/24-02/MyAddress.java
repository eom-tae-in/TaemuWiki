import java.net.*;
import java.nio.channels.*;

/** 이 상대에게 보낼 때 커널이 고르는 내 주소를 물어봐요. 패킷은 안 나가요. */
void main(String[] args) throws Exception {
  try (var udp = DatagramChannel.open(StandardProtocolFamily.INET)) {
    udp.connect(new InetSocketAddress(args[0], 9));     // UDP의 connect는 길만 골라요
    IO.println("보내는 주소 " + udp.getLocalAddress());
  }
  IO.println("getLocalHost " + InetAddress.getLocalHost());
}
