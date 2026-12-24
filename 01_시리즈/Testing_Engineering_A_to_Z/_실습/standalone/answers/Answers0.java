import java.util.List;

/** 연습문제 00과 01의 답을 실행해서 확인해요. java Answers0.java */
public class Answers0 {
    static int park(int minutes) {
        if (minutes <= 30) return 0;
        return 500 * ((minutes - 30) / 15 + 1);
    }

    static int fixed(int minutes) {
        if (minutes <= 30) return 0;
        return 500 * ((minutes - 31) / 15 + 1);
    }

    public static void main(String[] args) {
        for (int m : new int[]{30, 31, 44, 45, 46, 60, 61})
            System.out.printf("%d분: 틀린 식 %d원, 고친 식 %d원%n", m, park(m), fixed(m));

        int compared = 0;
        for (int won : List.<Integer>of()) compared++;      // 목록이 비면 한 번도 비교하지 않아요
        System.out.println("빈 목록에서 비교한 횟수: " + compared);
    }
}
