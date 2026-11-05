package shop;

import java.math.BigDecimal;
import java.util.*;

// 일부러 흔한 실수를 모아 둔 코드 (정적 분석 도구들이 무엇을 잡는지 보기)
public class Buggy {
    static final int maxRetry = 3;                                   // 상수 이름 관례 위반
    private int unused;                                              // 쓰지 않는 필드

    public static boolean sameUser(String a, String b) {
        return a == b;                                               // 문자열을 == 로 비교
    }

    public static String normalize(String name) {
        name.trim();                                                 // 반환값을 버림 (문자열은 불변)
        return name.toLowerCase();
    }

    public static BigDecimal total(List<BigDecimal> prices) {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal p : prices) sum.add(p);                      // 반환값을 버림 (BigDecimal도 불변)
        return sum.add(new BigDecimal(0.1));                         // double로 만든 BigDecimal
    }

    @SuppressWarnings("rawtypes")
    public static int level(int code) {
        List raw = new ArrayList();                                  // 원시 타입
        int r = 0;
        switch (code) {
            case 1: r = 10;                                          // break 빠짐 → 다음 case로 흘러감
            case 2: r = 20; break;
            default: r = 0;
        }
        try {
            return r / 0;                                            // 0으로 나눔
        } finally {
            return -1;                                               // finally에서 return
        }
    }

    public static void retry(Runnable job) {
        try { job.run(); } catch (Throwable t) { }                   // 모든 것을 삼키는 빈 catch
    }
}
