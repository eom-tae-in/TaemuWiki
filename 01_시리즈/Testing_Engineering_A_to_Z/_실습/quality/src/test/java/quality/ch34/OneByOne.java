package quality.ch34;

import quality.ch32.Fees;

import java.util.*;
import java.util.stream.*;

/** 여덟 예제에서 하나씩 빼고, 그래도 잡히는 결함을 세요. */
public class OneByOne {
    record Example(long seconds, long won) {}
    static final List<Example> EIGHT = List.of(new Example(0, 0), new Example(1, 200), new Example(599, 200), new Example(600, 200),
            new Example(601, 400), new Example(1199, 400), new Example(1200, 400), new Example(1201, 600));

    static String caught(List<Example> examples) {
        return Stream.of(Fees.values()).skip(1).filter(f -> examples.stream().anyMatch(e -> f.price(e.seconds()) != e.won()))
                .map(Enum::name).collect(Collectors.joining(" "));
    }
    public static void main(String[] args) {
        System.out.println("여덟 개 모두: " + caught(EIGHT));
        for (Example out : EIGHT) {
            var rest = new ArrayList<>(EIGHT); rest.remove(out);
            System.out.printf("%,5d초를 뺌: %s%n", out.seconds(), caught(rest));
        }
        // 다섯 결함을 여덟 개만큼 잡는 가장 작은 묶음을 모두 찾아요
        String all = caught(EIGHT);
        for (int size = 1; size <= 8; size++) {
            int n = size;
            var smallest = IntStream.range(0, 256).filter(b -> Integer.bitCount(b) == n)
                    .mapToObj(b -> IntStream.range(0, 8).filter(i -> (b >> i & 1) == 1).mapToObj(EIGHT::get).toList())
                    .filter(l -> caught(l).equals(all)).toList();
            if (smallest.isEmpty()) continue;
            System.out.printf("같은 결함을 잡는 가장 작은 묶음: %d개짜리 %d가지%n", size, smallest.size());
            System.out.println("  예: " + smallest.get(0).stream().map(e -> e.seconds() + "초").collect(Collectors.joining(", ")));
            break;
        }
    }
}
