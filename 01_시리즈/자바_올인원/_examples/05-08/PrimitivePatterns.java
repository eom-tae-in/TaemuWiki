/**
 * 기본형 패턴 (Preview) — JDK 25에서는 3번째 Preview(JEP 507)
 * 실행: java --enable-preview --source 25 PrimitivePatterns.java
 */
public class PrimitivePatterns {

    // ① instanceof의 새 의미: "값을 잃지 않고 그 타입에 담을 수 있는가?"
    static void exactness() {
        int big = 1000, small = 100;
        System.out.println("① 1000 instanceof byte  → " + (big instanceof byte));
        System.out.println("① 100 instanceof byte   → " + (small instanceof byte b ? "true, b=" + b : "false"));
        int f1 = 16_777_216, f2 = 16_777_217;                    // 2^24, 2^24 + 1
        System.out.println("① 16777216 instanceof float → " + (f1 instanceof float) + ", 16777217 → " + (f2 instanceof float));
        double d1 = 3.0, d2 = 3.5, negZero = -0.0, nan = Double.NaN;
        System.out.println("① 3.0 instanceof int → " + (d1 instanceof int i ? "true, i=" + i : "false") + ", 3.5 → " + (d2 instanceof int));
        System.out.println("① -0.0 instanceof int → " + (negZero instanceof int) + ", NaN instanceof float → " + (nan instanceof float));
        int code = 65;
        System.out.println("① 65 instanceof char → " + (code instanceof char c ? "true, c=" + c : "false") + ", -1 → " + (-1 instanceof char));
        long l = 1L << 40;
        System.out.println("① 2^40 instanceof int → " + (l instanceof int) + ", (int) 캐스트하면 → " + (int) l);
    }

    // ② 기본형 switch: long, double, boolean도 이제 선택 값으로
    static String sizeLabel(long bytes) {
        return switch (bytes) {
            case 0L -> "비어 있음";
            case long b when b < 1_024 -> b + " B";
            case long b when b < 1_048_576 -> (b / 1_024) + " KB";
            case long b -> (b / 1_048_576) + " MB";
        };
    }
    static String temp(double c) {
        return switch (c) {
            case Double.NaN -> "측정 실패";                 // 상수 라벨: 모든 NaN에 맞음(표현 동등성)
            case double t when t < 0 -> "영하";
            case double t -> "영상";
        };
    }
    static String flag(boolean on) {
        return switch (on) {                    // case true / case false로 완전
            case true -> "켜짐";
            case false -> "꺼짐";
        };
    }

    // ③ int switch에 타입 패턴: "byte에 들어가는 값"으로 분기
    static String fits(int v) {
        return switch (v) {
            case byte b  -> "byte에 들어감 (" + b + ")";
            case short s -> "short에 들어감 (" + s + ")";
            case int i   -> "int만 가능 (" + i + ")";
        };
    }

    // ④ 레코드 패턴 안의 기본형 패턴: 컴포넌트가 좁은 타입에 맞는지까지
    record Pixel(int r, int g, int b) {}
    static String pixel(Object o) {
        return switch (o) {
            case Pixel(byte r, byte g, byte b) -> "작은 값 픽셀";       // 모두 -128~127
            case Pixel(int r, int g, int b) when r == g && g == b -> "회색 " + r;
            case Pixel p -> "색 " + p;
            default -> "픽셀 아님";
        };
    }

    // ⑤ 참조 → 기본형: 언박싱도 패턴으로
    static String unbox(Object o) {
        return switch (o) {
            case int i when i > 0 -> "양의 int " + i;          // Integer일 때만
            case double d -> "double " + d;                   // Double일 때만 (Integer는 안 맞음)
            default -> "기타 " + o;
        };
    }

    public static void main(String[] args) {
        exactness();
        System.out.println("② " + sizeLabel(0) + " / " + sizeLabel(512) + " / " + sizeLabel(4096) + " / " + sizeLabel(5_000_000));
        System.out.println("② " + temp(-3.5) + " / " + temp(21) + " / " + temp(Double.NaN) + " / " + flag(true));
        System.out.println("③ " + fits(100) + " / " + fits(1000) + " / " + fits(100_000));
        System.out.println("④ " + pixel(new Pixel(1, 2, 3)) + " / " + pixel(new Pixel(200, 200, 200)) + " / " + pixel(new Pixel(255, 0, 9)));
        System.out.println("⑤ " + unbox(7) + " / " + unbox(-7) + " / " + unbox(2.5) + " / " + unbox(7L));
    }
}
