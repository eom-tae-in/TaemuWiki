import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 27-04 퀴즈 2: 출력 예측 — try-with-resources 순서와 가려진 예외, 문자열 switch, Objects(Java 7). */
public class Quiz {
    static final List<String> LOG = new ArrayList<>();

    record R(String name) implements AutoCloseable {
        R { LOG.add("open " + name); }
        @Override public void close() {
            LOG.add("close " + name);
            if (name.equals("b")) throw new IllegalStateException("close-b");
        }
    }

    static String kind(String s) {
        switch (s) {
            case "Aa": return "Aa";
            case "BB": return "BB";
            default: return "기타";
        }
    }

    public static void main(String[] args) {
        try (R a = new R("a"); R b = new R("b")) {
            LOG.add("body");
        } catch (IllegalStateException e) {
            LOG.add("caught " + e.getMessage() + " suppressed=" + e.getSuppressed().length);
        }
        System.out.println(LOG);

        System.out.println(kind("BB") + " " + ("Aa".hashCode() == "BB".hashCode()) + " " + (0b1_0000 + 1_000));

        System.out.println(Objects.equals(null, null) + " " + Objects.hash(1, 2) + " " + Objects.toString(null, "기본"));
    }
}
