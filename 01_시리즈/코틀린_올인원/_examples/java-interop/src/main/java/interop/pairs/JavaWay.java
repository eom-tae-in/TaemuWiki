package interop.pairs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** 자바에서 흔히 쓰는 모양. 같은 일을 하는 KotlinWay.kt와 짝을 이룬다. */
public final class JavaWay {
    private JavaWay() {}

    // region report
    public static List<String> report(List<Order> orders) {
        Map<String, Integer> totals = new HashMap<>();
        for (Order order : orders) {
            if (order.customer() == null) {
                continue;
            }
            totals.merge(order.customer(), order.price(), Integer::sum);
        }
        return totals.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .map(entry -> entry.getKey() + ": " + entry.getValue() + "원")
            .collect(Collectors.toList());
    }
    // endregion

    public static String size(int count) {
        return count >= 10 ? "많음" : "적음";
    }

    public static String describe(Object value) {
        if (value instanceof String text && !text.isEmpty()) {
            return "글 " + text.length();
        }
        return switch (value) {
            case Integer number when number > 0 -> "양수";
            case Integer number -> "0 이하";
            default -> "모름";
        };
    }

    public static String cityOrUnknown(String city) {
        return Optional.ofNullable(city).map(String::trim).filter(it -> !it.isEmpty()).orElse("모름");
    }

    public static String countdown() {
        StringBuilder text = new StringBuilder();
        for (int i = 3; i > 0; i--) {
            text.append(i).append(' ');
        }
        return text.toString();
    }

    public static Map<Boolean, List<Integer>> split(List<Integer> numbers) {
        return numbers.stream().collect(Collectors.partitioningBy(it -> it % 2 == 0));
    }

    public static List<Order> sorted(List<Order> orders) {
        return orders.stream()
            .sorted(Comparator.comparing(Order::menu).thenComparing(Order::price, Comparator.reverseOrder()))
            .toList();
    }

    public static Map<String, List<String>> index(List<String> words) {
        Map<String, List<String>> result = new HashMap<>();
        for (String word : words) {
            result.computeIfAbsent(word.substring(0, 1), key -> new ArrayList<>()).add(word);
        }
        return result;
    }

    public static int sumOfSquares(int end) {
        return IntStream.range(0, end).map(it -> it * it).sum();
    }

    // region traps
    public static boolean sameText() {
        return new String("라떼") == new String("라떼");
    }

    public static List<String> splitByDot() {
        return List.of("2026.12.24".split("."));
    }

    public static List<String> splitByComma() {
        return List.of("라떼,모카,,".split(","));
    }

    public static List<Integer> removeOne() {
        List<Integer> numbers = new ArrayList<>(List.of(3, 2, 1));
        numbers.remove(1);
        return numbers;
    }
    // endregion

    public static Object nextLetter() {
        return 'a' + 1;
    }

    public static Map<String, Order> byMenu(List<Order> orders) {
        return orders.stream().collect(Collectors.toMap(Order::menu, order -> order));
    }

    public static List<String> groupKeys(List<String> words) {
        return new ArrayList<>(words.stream().collect(Collectors.groupingBy(it -> it)).keySet());
    }

    public static List<String> streamOrder(List<Integer> numbers) {
        List<String> log = new ArrayList<>();
        numbers.stream()
            .filter(it -> { log.add("거르기 " + it); return true; })
            .map(it -> { log.add("바꾸기 " + it); return it * 2; })
            .toList();
        return log;
    }

    public static void storeWrongType() {
        Object[] boxes = new String[1];
        boxes[0] = 1;
    }

    public static String textBlock() {
        return """
            첫 줄
              둘째 줄\t끝
            """;
    }
}
