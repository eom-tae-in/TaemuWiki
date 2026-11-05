import java.util.Locale;

/** 포맷팅과 로캘: 숫자 모양이 나라마다 달라요 */
public class LocaleTraps {
    public static void main(String[] args) {
        double price = 1234567.891;
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.GERMANY, Locale.FRANCE, Locale.forLanguageTag("ar-EG"), Locale.ROOT}) {
            System.out.printf("%-6s %s%n", l.toLanguageTag(), String.format(l, "%,.2f / %d", price, 42));
        }

        // 기본 로캘이 독일어인 서버에서 CSV를 만든다면?
        Locale.setDefault(Locale.GERMANY);
        String csv = String.format("%.2f,%.2f", 1.5, 2.25);
        System.out.println("기본 로캘 de: \"" + csv + "\" → 쉼표로 나누면 " + csv.split(",").length + "칸");
        System.out.println("Locale.ROOT  : \"" + String.format(Locale.ROOT, "%.2f,%.2f", 1.5, 2.25) + "\"");
        Locale.setDefault(Locale.KOREA);

        // 너비는 "글자 수" 기준 — 화면 폭이 아니에요
        System.out.println("+----------+------+");
        System.out.printf("|%-10s|%6s|%n", "java", "1");
        System.out.printf("|%-10s|%6s|%n", "자바", "2");
        System.out.printf("|%-10s|%6s|%n", "자바스크립트", "3");
        System.out.println("+----------+------+");
    }
}
