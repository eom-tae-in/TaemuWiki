/** 27-01 퀴즈 2: 출력 예측 — Runtime.Version으로 버전 비교하기. */
public class Quiz {
    public static void main(String[] args) {
        Runtime.Version a = Runtime.Version.parse("17.0.10");
        Runtime.Version b = Runtime.Version.parse("17.0.9");
        System.out.println((a.compareTo(b) > 0 ? "a" : "b") + " " + ("17.0.10".compareTo("17.0.9") > 0 ? "a" : "b"));

        Runtime.Version ga = Runtime.Version.parse("22+36");
        Runtime.Version ea = Runtime.Version.parse("22-ea+5");
        System.out.println(ga.feature() + " " + ga.build().orElseThrow() + " " + ea.pre().orElseThrow() + " " + Integer.signum(ea.compareTo(ga)));

        Runtime.Version x = Runtime.Version.parse("25.0.4.1+1-ubuntu");
        Runtime.Version y = Runtime.Version.parse("25.0.4.1+1-temurin");
        System.out.println(x.version() + " " + x.equals(y) + " " + x.compareToIgnoreOptional(y));
    }
}
