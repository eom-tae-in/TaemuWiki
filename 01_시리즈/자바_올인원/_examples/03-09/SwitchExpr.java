/**
 * 03-09 실습 — switch 표현식과 화살표 문법
 *   javac -d out Day.java SwitchExpr.java && java -cp out SwitchExpr
 */
public class SwitchExpr {
    static String kind(Day d) {
        return switch (d) {                         // 값을 돌려주는 switch 표현식
            case SAT, SUN -> "주말";
            case MON, TUE, WED, THU, FRI -> "평일";   // default 없이도 OK: enum의 모든 값을 다룸
        };
    }

    static int workHours(Day d) {
        return switch (d) {
            case SAT, SUN -> 0;
            case FRI -> {                           // 여러 줄이면 블록 + yield
                int base = 8;
                int earlyLeave = 2;
                yield base - earlyLeave;
            }
            default -> 8;
        };
    }

    static String oldStyleExpr(int code) {
        return switch (code) {                      // 콜론 라벨도 표현식에서 쓸 수 있어요
            case 200:
                yield "OK";
            case 404:
                yield "Not Found";
            default:
                yield "기타 " + code;
        };
    }

    public static void main(String[] args) {
        for (Day d : Day.values()) {
            System.out.print(d + "=" + kind(d) + "/" + workHours(d) + "h ");
        }
        System.out.println();
        System.out.println(oldStyleExpr(200) + ", " + oldStyleExpr(404) + ", " + oldStyleExpr(500));

        int level = 3;
        switch (level) {                            // 화살표 switch "문": fall-through 없음
            case 3 -> System.out.println("삭제 권한");
            case 2 -> System.out.println("수정 권한");
            default -> System.out.println("읽기 권한");
        }

        Object o = switch (level) { case 1 -> 1; default -> 2.0; };   // 결과 타입 맞추기(03-04)
        System.out.println("결과 = " + o + " (" + o.getClass().getSimpleName() + ")");
    }
}
