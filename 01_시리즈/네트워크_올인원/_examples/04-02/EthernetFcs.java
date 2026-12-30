import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import java.util.zip.CRC32;

/** Ethernet 프레임을 만들고 검사값(FCS)으로 손상을 찾아요. java.util.zip.CRC32는 Ethernet과 같은 CRC-32를 계산해요. */
public class EthernetFcs {
    static final HexFormat HEX = HexFormat.of();

    public static void main(String[] args) {
        byte[] frame = build("00005e005302", "00005e005310", 0x0800, "hello".getBytes());
        System.out.println("프레임 " + frame.length + "바이트");
        System.out.println("  목적지 MAC  " + HEX.formatHex(frame, 0, 6));
        System.out.println("  출발지 MAC  " + HEX.formatHex(frame, 6, 12));
        System.out.println("  EtherType   " + HEX.formatHex(frame, 12, 14));
        System.out.println("  데이터      " + HEX.formatHex(frame, 14, 24) + "... (46바이트로 채움)");
        System.out.println("  FCS         " + HEX.formatHex(frame, 60, 64));
        System.out.println("그대로 받으면: " + verdict(frame));

        byte[] one = frame.clone();
        one[20] ^= 0x01;
        System.out.println("비트 하나가 뒤집히면: " + verdict(one));

        byte[] swapped = frame.clone();
        byte t = swapped[14]; swapped[14] = swapped[15]; swapped[15] = t;
        System.out.println("이웃한 두 바이트가 바뀌면: " + verdict(swapped));

        byte[] forged = build("00005e005302", "00005e005310", 0x0800, "HELLO".getBytes());
        System.out.println("누가 내용을 바꾸고 FCS도 다시 계산하면: " + verdict(forged));
    }

    static byte[] build(String dst, String src, int type, byte[] data) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(HEX.parseHex(dst));
        out.writeBytes(HEX.parseHex(src));
        out.write(type >> 8);
        out.write(type);
        out.writeBytes(data);
        while (out.size() < 60) out.write(0);              // FCS를 뺀 최소 길이 60바이트까지 0으로 채워요
        long crc = crc(out.toByteArray(), out.size());
        for (int i = 0; i < 4; i++) out.write((int) (crc >> (8 * i)));   // 낮은 바이트부터 보내요
        return out.toByteArray();
    }

    static long crc(byte[] bytes, int length) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, length);
        return crc.getValue();
    }

    static String verdict(byte[] frame) {
        long expected = crc(frame, frame.length - 4), actual = 0;
        for (int i = 0; i < 4; i++) actual |= (frame[frame.length - 4 + i] & 0xffL) << (8 * i);
        return expected == actual ? "정상, 위층으로 올려요" : "손상, 조용히 버려요";
    }
}
