import java.lang.reflect.ClassFileFormatVersion;
import java.util.HexFormat;

public class Quiz {
    public static void main(String[] args) {
        System.out.println(ClassFileFormatVersion.RELEASE_8.major() + " " + ClassFileFormatVersion.fromMajor(61) + " " + ClassFileFormatVersion.RELEASE_1.major());
        System.out.println(ClassFileFormatVersion.valueOf(Runtime.Version.parse("17.0.9")) + " " + ClassFileFormatVersion.RELEASE_21.runtimeVersion());

        byte[] head = {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE, 0, 0, 0, 65};
        int major = ((head[6] & 0xFF) << 8) | (head[7] & 0xFF);
        System.out.println(HexFormat.of().withUpperCase().formatHex(head, 0, 4) + " " + major + " " + (major - 44));

        String r;
        try { ClassFileFormatVersion.fromMajor(44); r = "ok"; } catch (IllegalArgumentException e) { r = "IAE"; }
        System.out.println(r);
    }
}
