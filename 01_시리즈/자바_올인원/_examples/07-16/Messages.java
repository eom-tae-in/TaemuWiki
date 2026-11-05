import java.text.MessageFormat;
import java.util.*;

/** ResourceBundle: 언어별 메시지 */
public class Messages {
    public static void main(String[] args) {
        for (Locale l : new Locale[]{Locale.KOREA, Locale.US, Locale.JAPAN, Locale.of("fr")}) {
            ResourceBundle b = ResourceBundle.getBundle("i18n.messages", l);
            String greeting = b.getString("greeting");
            String ordersPattern = b.getString("orders");
            // 메시지 안의 {0}, {1}은 MessageFormat으로 채우고, 로캘도 넘겨요
            String orders = new MessageFormat(ordersPattern, l).format(new Object[]{"태인", 1234});
            System.out.printf("%-6s %-20s %s (번들=%s)%n", l.toLanguageTag(), greeting, orders, b.getLocale().toLanguageTag().isEmpty() ? "기본(root)" : b.getLocale().toLanguageTag());
        }
    }
}
