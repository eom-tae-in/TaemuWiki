import java.util.*;

/** 16-03 퀴즈 2 — 출력을 예측해 보세요. */
public class Quiz {
    public static void main(String[] args) {
        // 장난감 힙: 객체 A~E가 칸 0부터 차례로 놓여 있음
        String names = "ABCDE";
        int[] size = { 2, 3, 1, 2, 3 };
        boolean[] live = { true, false, true, false, true };   // 표시 결과

        // (1) 마크-컴팩트: 살아 있는 것을 앞으로 밀어 붙인 새 주소
        StringBuilder sb = new StringBuilder();
        int dest = 0;
        for (int i = 0; i < 5; i++)
            if (live[i]) { sb.append(names.charAt(i)).append(dest).append(' '); dest += size[i]; }
        System.out.println(sb + "free=" + dest);

        // (2) 참조 카운팅: 루트→A, A→B, B→C, C→B, D→E
        int[][] out = { { 1 }, { 2 }, { 1 }, { 4 }, {} };
        int[] rc = { 1, 2, 1, 0, 1 };
        rc[0]--;                                  // 루트가 A를 놓음
        Deque<Integer> q = new ArrayDeque<>();
        boolean[] freed = new boolean[5];
        for (int i = 0; i < 5; i++) if (rc[i] == 0) q.add(i);
        while (!q.isEmpty()) {
            int o = q.poll();
            if (freed[o]) continue;
            freed[o] = true;
            for (int t : out[o]) if (--rc[t] == 0) q.add(t);
        }
        StringBuilder left = new StringBuilder();
        for (int i = 0; i < 5; i++) if (!freed[i]) left.append(names.charAt(i)).append(rc[i]);
        System.out.println("left=" + left);
    }
}
