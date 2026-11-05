/**
 * 03-08 실습 — if와 전통적인 switch
 *   java Conditions.java
 */
public class Conditions {
    static String grade(int score) {
        if (score < 0 || score > 100) {          // 보호 조건 먼저(가드 절)
            return "잘못된 점수";
        }
        if (score >= 90) {
            return "A";
        } else if (score >= 80) {
            return "B";
        } else {
            return "C";
        }
    }

    static void fallThrough(int level) {
        System.out.print("level " + level + " 권한: ");
        switch (level) {
            case 3:
                System.out.print("삭제 ");          // break 없음 → 아래로 흘러내려요
            case 2:
                System.out.print("수정 ");
            case 1:
                System.out.print("읽기 ");
                break;
            default:
                System.out.print("없음 ");
        }
        System.out.println();
    }

    static int daysIn(String month) {
        switch (month) {                          // 7+: String
            case "FEB":
                return 28;
            case "APR": case "JUN":               // 여러 라벨(옛 방식)
            case "SEP", "NOV":                    // 14+: 쉼표로 여러 라벨
                return 30;
            default:
                return 31;
        }
    }

    public static void main(String[] args) {
        System.out.println(grade(95) + " " + grade(85) + " " + grade(42) + " " + grade(120));
        fallThrough(3);
        fallThrough(2);
        fallThrough(1);
        fallThrough(0);
        System.out.println("FEB=" + daysIn("FEB") + ", JUN=" + daysIn("JUN") + ", NOV=" + daysIn("NOV") + ", JAN=" + daysIn("JAN"));

        // 매달린 else: else는 가장 가까운 if와 짝이에요
        int x = 5, y = -1;
        if (x > 0)
            if (y > 0)
                System.out.println("둘 다 양수");
        else                                      // 들여쓰기는 바깥 if 같지만…
            System.out.println("이 else는 안쪽 if (y > 0)의 짝이에요");

        String month = null;
        try {
            daysIn(month);
        } catch (NullPointerException e) {
            System.out.println("switch(null) → NPE: " + e.getMessage());
        }
    }
}
