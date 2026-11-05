import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HexFormat;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ByteBuffer ports = ByteBuffer.allocate(4).putShort((short) 8080).putShort((short) 50000);
        System.out.println(HexFormat.of().formatHex(ports.array()) + " " + ports.getShort(2) + " " + (ports.getShort(2) & 0xFFFF));

        byte[] ip = InetAddress.getByName("192.168.0.1").getAddress();
        int asInt = ByteBuffer.wrap(ip).getInt();
        System.out.println(ip[0] + " " + (ip[0] & 0xFF) + " " + asInt + " " + Integer.toUnsignedString(asInt));

        ByteBuffer le = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort((short) 8080);
        System.out.println(HexFormat.of().formatHex(le.array()) + " " + ByteBuffer.allocate(1).order());
    }
}
