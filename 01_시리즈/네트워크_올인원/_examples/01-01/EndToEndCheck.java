import java.util.zip.CRC32;

/** 구간마다 검사해도 중간 기기 안에서 바뀐 데이터는 못 잡는다는 것을 보여 줘요. JDK 25에서 실행했어요. */
public class EndToEndCheck {
    static long crc(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return crc.getValue();
    }

    /** 링크 한 구간: 보내는 쪽이 검사값을 붙이고 받는 쪽이 바로 확인해요. */
    static byte[] link(String name, byte[] data) {
        long attached = crc(data);
        byte[] received = data.clone();
        System.out.printf("  %s 구간 검사: %s%n", name, crc(received) == attached ? "통과" : "실패");
        return received;
    }

    /** 중간 기기: 고장 난 메모리가 한 글자를 바꿔요. */
    static byte[] brokenRelay(byte[] data) {
        byte[] copy = data.clone();
        copy[7] = '9';
        return copy;
    }

    public static void main(String[] args) {
        byte[] original = "amount=1000".getBytes();
        long endToEnd = crc(original);

        byte[] atRelay = link("보내는 쪽 → 중간", original);
        byte[] arrived = link("중간 → 받는 쪽", brokenRelay(atRelay));

        System.out.println("도착한 내용: " + new String(arrived));
        System.out.println("종단 간 검사: " + (crc(arrived) == endToEnd ? "통과" : "실패, 다시 받아야 해요"));
    }
}
