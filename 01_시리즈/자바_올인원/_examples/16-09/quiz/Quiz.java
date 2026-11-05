import java.util.*;

/** 16-09 퀴즈 2 — 출력을 예측해 보세요. (옛 ZGC의 컬러 포인터와 읽기 장벽을 아주 단순하게 흉내 낸 장난감) */
public class Quiz {
    static final long M0 = 1L << 42, M1 = 1L << 43, R = 1L << 44, COLORS = M0 | M1 | R;
    static long good = R;                                     // 지금의 '좋은 색'
    static Map<Long, Long> forwarding = new HashMap<>();       // 옮긴 객체: 옛 주소 → 새 주소
    static long[] heapField = new long[1];                    // 힙 안의 참조 필드 하나
    static int slow = 0;                                      // 느린 길로 간 횟수

    static long load(int i) {                                 // 읽기 장벽
        long p = heapField[i];
        if ((p & COLORS) != good) {                           // 색이 나쁘면 느린 길
            slow++;
            long addr = p & ~COLORS;
            addr = forwarding.getOrDefault(addr, addr);       // 옮겨졌으면 새 주소로
            p = addr | good;
            heapField[i] = p;                                 // 고친 포인터를 필드에 다시 써 둠(자가 치유)
        }
        return p & ~COLORS;
    }

    public static void main(String[] args) {
        heapField[0] = 0x1000 | R;
        System.out.print(Long.toHexString(load(0)) + " " + slow + " | ");
        good = M0;                                            // 표시 시작: 좋은 색이 바뀜
        load(0); load(0);
        System.out.print(slow + " | ");
        forwarding.put(0x1000L, 0x8000L);                     // GC가 객체를 옮김
        good = R;                                             // 재배치 단계: 좋은 색이 다시 바뀜
        long a = load(0), b = load(0);
        System.out.println(Long.toHexString(a) + " " + Long.toHexString(b) + " " + slow);
    }
}
