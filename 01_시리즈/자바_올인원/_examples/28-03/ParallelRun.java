import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 28-03 병행 실행(parallel run) 실습. 실행: java -Dstdout.encoding=UTF-8 ParallelRun.java
 * 모든 요청을 옛 계산과 새 계산에 둘 다 보내고, 사용자에게는 옛 결과만 주면서 다른 곳을 기록해요.
 * 새 구현에는 일부러 실수 하나(>= 를 > 로)와 예외 하나를 넣어 두었어요.
 */
public class ParallelRun {
    interface Invoice { String issue(String type, long amount, boolean coupon); }

    static class Legacy implements Invoice {
        public String issue(String type, long amount, boolean coupon) {
            long a = amount;
            if (type.equals("VIP")) { if (amount >= 100_000) a = a * 85 / 100; else a = a * 90 / 100; }
            else if (type.equals("NEW") && coupon) a = Math.max(0, a - 3_000);
            else if (amount > 50_000 && type.equals("REG")) a = a * 97 / 100;
            return "INV-" + System.nanoTime() + " total=" + a;
        }
    }

    static class Modern implements Invoice {
        public String issue(String type, long amount, boolean coupon) {
            long a = switch (type) {
                case "VIP" -> amount * (amount > 100_000 ? 85 : 90) / 100;          // 실수: 원래는 >=
                case "NEW" -> coupon ? Math.max(0, amount - 3_000) : amount;
                case "REG" -> amount > 50_000 ? amount * 97 / 100 : amount;
                default -> throw new IllegalArgumentException("모르는 고객 유형 " + type);   // 옛 코드는 조용히 정가를 받았음
            };
            return "INV-" + System.nanoTime() + " total=" + a;
        }
    }

    /** 번호처럼 매번 달라지는 부분을 지우고 비교해요 */
    static String scrub(String s) { return s.replaceAll("INV-\\d+", "INV-?"); }

    static class Router implements Invoice {
        final Invoice legacy = new Legacy(), modern = new Modern();
        final List<String> log = new ArrayList<>();
        boolean useNew = false;
        int compared, different, failed;

        public String issue(String type, long amount, boolean coupon) {
            String old = legacy.issue(type, amount, coupon);
            try {
                compared++;
                String neu = modern.issue(type, amount, coupon);
                if (!scrub(old).equals(scrub(neu))) { different++; log.add(type + " " + amount + " " + coupon + ": " + scrub(old) + " vs " + scrub(neu)); }
                if (useNew) return neu;
            } catch (RuntimeException e) { failed++; log.add(type + " " + amount + ": 새 쪽 실패 " + e.getMessage()); }   // 사용자에게 가지 않게
            return old;
        }
    }

    public static void main(String[] args) {
        var router = new Router();
        var rnd = new Random(1);
        String[] types = {"VIP", "REG", "REG", "REG", "NEW"};
        int broken = 0;
        for (int i = 0; i < 10_000; i++) {
            String type = i % 2500 == 7 ? "STAFF" : types[rnd.nextInt(types.length)];
            long amount = (rnd.nextInt(30) + 1) * 10_000L;
            String answer = router.issue(type, amount, rnd.nextBoolean());
            if (!answer.startsWith("INV-")) broken++;
        }
        System.out.println("요청 " + router.compared + "건을 둘 다에 보냄 → 결과가 다름 " + router.different + "건, 새 쪽 예외 " + router.failed + "건, 사용자가 본 오류 " + broken + "건");
        router.log.stream().distinct().sorted().forEach(l -> System.out.println("  " + l));
    }
}
