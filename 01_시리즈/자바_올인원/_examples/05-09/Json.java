import java.util.*;
import java.util.stream.*;

/** 데이터 지향의 고전 예제: JSON 값을 sealed + record로, 연산은 바깥 함수로 */
public class Json {
    sealed interface JsonValue permits JNull, JBool, JNum, JStr, JArr, JObj {}
    enum JNull implements JsonValue { INSTANCE }                     // 값이 하나뿐 → enum
    record JBool(boolean v) implements JsonValue {}
    record JNum(double v) implements JsonValue {}
    record JStr(String v) implements JsonValue { JStr { Objects.requireNonNull(v); } }
    record JArr(List<JsonValue> items) implements JsonValue { JArr { items = List.copyOf(items); } }
    record JObj(Map<String, JsonValue> fields) implements JsonValue {
        JObj { fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields)); }   // 순서 유지 + 불변
    }

    // 연산 1: 문자열로 그리기
    static String render(JsonValue j) {
        return switch (j) {
            case JNull _          -> "null";
            case JBool(var b)     -> String.valueOf(b);
            case JNum(var n) when n == Math.rint(n) && Math.abs(n) < 1e15 -> String.valueOf((long) n);
            case JNum(var n)      -> String.valueOf(n);
            case JStr(var s)      -> "\"" + s.replace("\"", "\\\"") + "\"";
            case JArr(var items)  -> items.stream().map(Json::render).collect(Collectors.joining(",", "[", "]"));
            case JObj(var fields) -> fields.entrySet().stream()
                                           .map(e -> "\"" + e.getKey() + "\":" + render(e.getValue()))
                                           .collect(Collectors.joining(",", "{", "}"));
        };
    }

    // 연산 2: 경로로 문자열 꺼내기 — 모양이 안 맞으면 Optional.empty()
    static Optional<String> stringAt(JsonValue j, String... path) {
        JsonValue cur = j;
        for (String key : path) {
            if (cur instanceof JObj(var fields) && fields.get(key) instanceof JsonValue next) cur = next;
            else return Optional.empty();
        }
        return cur instanceof JStr(var s) ? Optional.of(s) : Optional.empty();
    }

    // 연산 3: 숫자 전부 더하기 (재귀)
    static double sum(JsonValue j) {
        return switch (j) {
            case JNum(var n)      -> n;
            case JArr(var items)  -> items.stream().mapToDouble(Json::sum).sum();
            case JObj(var fields) -> fields.values().stream().mapToDouble(Json::sum).sum();
            case JNull _, JBool _, JStr _ -> 0;
        };
    }

    public static void main(String[] args) {
        JsonValue order = new JObj(Map.of(
            "id", new JNum(1),
            "customer", new JObj(Map.of("name", new JStr("태인"), "vip", new JBool(true))),
            "items", new JArr(List.of(new JNum(12000), new JNum(18000))),
            "memo", JNull.INSTANCE));
        String text = render(order);
        System.out.println("render 길이 " + text.length() + ", 'customer' 포함? " + text.contains("\"customer\":{"));
        System.out.println("customer.name → " + stringAt(order, "customer", "name"));
        System.out.println("customer.vip  → " + stringAt(order, "customer", "vip") + "  (문자열이 아니라서)");
        System.out.println("없는 경로     → " + stringAt(order, "shipping", "city"));
        System.out.println("숫자 합       → " + sum(order));
    }
}
