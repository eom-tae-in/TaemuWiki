import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** CRC32: 바이트가 깨졌는지 알아보는 4바이트 꼬리표 */
public class Checksums {
    static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    static long crc(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return crc.getValue();                          // 32비트 값을 long으로 (음수가 되지 않게)
    }

    static String hex(long v) { return HexFormat.of().toHexDigits((int) v); }

    public static void main(String[] args) throws IOException {
        // ① 같은 바이트면 같은 값, 한 글자만 달라도 다른 값
        System.out.println("① \"hello\" → " + hex(crc(utf8("hello"))) + ", \"hellp\" → " + hex(crc(utf8("hellp"))));

        // ② 나눠서 넣어도 같은 값 (큰 파일을 조금씩 읽으며 계산할 수 있다)
        CRC32 parts = new CRC32();
        parts.update(utf8("hel"));
        parts.update(utf8("lo"));
        System.out.println("② \"hel\", \"lo\"로 나눠 넣기 → " + hex(parts.getValue()));

        // ③ 1,000바이트를 일부러 망가뜨려 보기
        byte[] letter = new byte[1000];
        new Random(1).nextBytes(letter);
        System.out.println("③ 비트 하나 뒤집기 8000가지 중 발견 " + flipEveryBit(letter)
                + ", 이웃한 4바이트 망가뜨리기 997가지 중 발견 " + scrambleFourBytes(letter));

        // ④ ZIP 파일은 항목마다 CRC를 적어 두고, 읽을 때 다시 계산해 비교한다
        byte[] zip = zipOf("price.txt", utf8("10000"));
        System.out.println("④ 멀쩡한 ZIP: " + readFirst(zip));
        zip[indexOf(zip, utf8("10000"))] = '9';            // 저장된 파일의 한 바이트가 바뀌었다면
        try {
            readFirst(zip);
        } catch (ZipException e) {
            System.out.println("   한 바이트가 바뀐 ZIP: " + e);
        }

        // ⑤ 일부러 고친 사람은 꼬리표도 새로 단다
        byte[] message = utf8("송금: 10000원");
        long tag = crc(message);
        byte[] changed = utf8("송금: 99999원");
        long newTag = crc(changed);
        System.out.println("⑤ 원본 통과? " + (crc(message) == tag) + ", 금액만 고침 통과? " + (crc(changed) == tag)
                + ", 금액과 꼬리표를 함께 고침 통과? " + (crc(changed) == newTag));
    }

    static int flipEveryBit(byte[] data) {
        long tag = crc(data);
        int found = 0;
        for (int bit = 0; bit < data.length * 8; bit++) {
            data[bit / 8] ^= (byte) (1 << (bit % 8));
            if (crc(data) != tag) found++;
            data[bit / 8] ^= (byte) (1 << (bit % 8));      // 되돌리기
        }
        return found;
    }

    static int scrambleFourBytes(byte[] data) {
        long tag = crc(data);
        Random r = new Random(2);
        int found = 0;
        for (int at = 0; at + 4 <= data.length; at++) {
            byte[] copy = data.clone();
            for (int i = 0; i < 4; i++) copy[at + i] ^= (byte) (1 + r.nextInt(255));   // 네 바이트 모두 다른 값으로
            if (crc(copy) != tag) found++;
        }
        return found;
    }

    static byte[] zipOf(String name, byte[] data) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream out = new ZipOutputStream(bytes)) {
            ZipEntry e = new ZipEntry(name);
            e.setMethod(ZipEntry.STORED);                  // 압축하지 않고 그대로 저장
            e.setSize(data.length);
            e.setCrc(crc(data));
            out.putNextEntry(e);
            out.write(data);
        }
        return bytes.toByteArray();
    }

    static String readFirst(byte[] zip) throws IOException {
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry e = in.getNextEntry();
            byte[] data = in.readAllBytes();
            return "적힌 CRC " + hex(e.getCrc()) + ", 읽으며 계산한 CRC " + hex(crc(data));
        }
    }

    static int indexOf(byte[] all, byte[] part) {
        for (int i = 0; ; i++) if (Arrays.equals(all, i, i + part.length, part, 0, part.length)) return i;
    }
}
