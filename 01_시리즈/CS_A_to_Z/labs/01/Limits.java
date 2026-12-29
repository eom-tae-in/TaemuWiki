import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** 넣은 값과 나온 값이 달라지는 곳, 넓히는 때, 검사하는 순서를 한 줄씩 확인한다. */
public class Limits {
    record User(boolean active) { boolean isActive() { return active; } }

    public static void main(String[] args) {
        // region widen
        int seconds = 60 * 60 * 24 * 30;
        System.out.println("int끼리 곱하기         : " + seconds * 1000);
        long millis = seconds * 1000;
        System.out.println("담을 때만 넓히기       : " + millis);
        System.out.println("곱하기 전에 넓히기     : " + seconds * 1000L);
        System.out.println("단위를 아는 타입       : " + Duration.ofDays(30).toMillis());
        // endregion

        // region order
        User user = null;
        System.out.println("빈 값인지 먼저         : " + (user != null && user.isActive()));
        try {
            System.out.println(user.isActive() && user != null);
        } catch (NullPointerException e) {
            System.out.println("빈 값인지 나중에       : NullPointerException");
        }
        // endregion

        // region length
        System.out.println("비17의 길이            : " + "비17".length());
        System.out.println("비17의 바이트          : " + "비17".getBytes(StandardCharsets.UTF_8).length);
        byte[] wire = ByteBuffer.allocate(4).putInt(8080).array();
        ByteBuffer buffer = ByteBuffer.wrap(wire).order(ByteOrder.LITTLE_ENDIAN);
        System.out.println("8080을 거꾸로 읽기     : " + buffer.getInt());
        // endregion
    }
}
