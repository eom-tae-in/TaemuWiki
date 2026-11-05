import java.util.Locale;

/** Locale: 언어 + 지역 (+ 변형) */
public class LocaleBasics {
    public static void main(String[] args) {
        Locale ko = Locale.KOREA;                              // ko-KR
        Locale enUS = Locale.of("en", "US");                   // 19+ 권장(생성자는 deprecated)
        Locale tag = Locale.forLanguageTag("zh-Hans-CN");      // BCP 47 태그

        for (Locale l : new Locale[]{ko, enUS, tag, Locale.FRANCE}) {
            System.out.printf("%-10s 언어=%s 지역=%s 표시이름(한국어)=%s 표시이름(그 언어)=%s%n",
                    l.toLanguageTag(), l.getLanguage(), l.getCountry(),
                    l.getDisplayName(Locale.KOREA), l.getDisplayName(l));
        }

        // 기본 로캘은 두 종류 (07-09)
        System.out.println("기본(전체)=" + Locale.getDefault()
                + ", DISPLAY=" + Locale.getDefault(Locale.Category.DISPLAY)
                + ", FORMAT=" + Locale.getDefault(Locale.Category.FORMAT));
    }
}
