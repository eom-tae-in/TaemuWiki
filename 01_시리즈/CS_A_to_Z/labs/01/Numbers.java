import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.*;
import java.util.HexFormat;

/** 정수의 끝, 0.1의 정체, 돈의 표현, 바이트 순서를 확인한다. */
public class Numbers {
    // region bits
    static String bits8(int v) { return String.format("%8s", Integer.toBinaryString(v & 0xFF)).replace(' ', '0'); }
    // endregion

    public static void main(String[] args) {
        System.out.println("[2의 보수] byte 5 = " + bits8(5) + ", 뒤집으면 " + bits8(~5) + ", 1을 더하면 " + bits8(~5 + 1) + " = " + (byte) (~5 + 1));
        System.out.println("[끝을 넘기면] int 최댓값 " + Integer.MAX_VALUE + " + 1 = " + (Integer.MAX_VALUE + 1));
        int seconds = 60 * 60 * 24 * 30;
        System.out.println("[밀리초 계산] 30일 = " + seconds * 1000 + " (int로 곱함), " + seconds * 1000L + " (long으로 곱함)");
        try { Math.addExact(Integer.MAX_VALUE, 1); } catch (ArithmeticException e) { System.out.println("[addExact] " + e.getMessage()); }

        System.out.println("[0.1의 정체] " + new BigDecimal(0.1));
        System.out.println("[0.1 + 0.2] " + (0.1 + 0.2) + ", 0.3과 같은가 " + (0.1 + 0.2 == 0.3));
        double d = 0; for (int i = 0; i < 1000; i++) d += 0.1;
        System.out.println("[0.1을 1000번] double " + d + ", BigDecimal " + new BigDecimal("0.1").multiply(new BigDecimal(1000)));
        System.out.println("[큰 수의 틈] 2^53 + 1 을 double에 넣으면 " + String.format("%.0f", (double) ((1L << 53) + 1)));

        long won = 1000;
        System.out.println("[돈 나누기] 1000원을 3명이: 1인 " + won / 3 + "원, 남는 돈 " + won % 3 + "원");
        System.out.println("[반올림 규칙] 2.5 → HALF_UP " + new BigDecimal("2.5").setScale(0, RoundingMode.HALF_UP)
                + ", HALF_EVEN " + new BigDecimal("2.5").setScale(0, RoundingMode.HALF_EVEN));
        System.out.println("[BigDecimal 비교] 1.0 equals 1.00 → " + new BigDecimal("1.0").equals(new BigDecimal("1.00"))
                + ", compareTo → " + new BigDecimal("1.0").compareTo(new BigDecimal("1.00")));

        for (ByteOrder o : new ByteOrder[]{ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN})
            System.out.println("[" + o + "] 정수 8080 = " + HexFormat.ofDelimiter(" ").formatHex(ByteBuffer.allocate(4).order(o).putInt(8080).array()));
        System.out.println("[거꾸로 읽으면] 큰 쪽부터 쓴 8080을 작은 쪽부터 읽음 → "
                + ByteBuffer.wrap(ByteBuffer.allocate(4).putInt(8080).array()).order(ByteOrder.LITTLE_ENDIAN).getInt());
    }
}
