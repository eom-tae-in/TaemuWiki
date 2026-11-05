import java.util.Locale;

/** 대소문자 변환의 함정: 길이가 바뀌고, 로캘에 따라 결과가 달라져요 */
public class CaseTraps {
    public static void main(String[] args) {
        System.out.println("① \"straße\".toUpperCase() = " + "straße".toUpperCase(Locale.ROOT)
                + " (length " + "straße".length() + " → " + "straße".toUpperCase(Locale.ROOT).length() + ")");
        System.out.println("② Character.toUpperCase('ß') = " + Character.toUpperCase('ß') + "  ← char 하나로는 SS를 못 만듦");
        System.out.println("③ \"STRASSE\".equalsIgnoreCase(\"straße\") = " + "STRASSE".equalsIgnoreCase("straße"));

        Locale tr = Locale.forLanguageTag("tr");
        System.out.println("④ \"title\".toUpperCase(tr) = " + "title".toUpperCase(tr)
                + ", ROOT = " + "title".toUpperCase(Locale.ROOT));
        System.out.println("⑤ \"TITLE\".toLowerCase(tr) = " + "TITLE".toLowerCase(tr)
                + ", equals(\"title\")? " + "TITLE".toLowerCase(tr).equals("title"));

        // 기본 로캘이 터키어인 서버에서 "기본 toUpperCase"를 쓰면?
        Locale.setDefault(tr);
        String header = "x-request-id".toUpperCase();                 // 로캘 생략 = 기본 로캘
        System.out.println("⑥ 기본 로캘 tr: \"x-request-id\".toUpperCase() = " + header
                + ", equals(\"X-REQUEST-ID\")? " + header.equals("X-REQUEST-ID"));
        System.out.println("⑦ 대신 Locale.ROOT: " + "x-request-id".toUpperCase(Locale.ROOT).equals("X-REQUEST-ID"));
    }
}
