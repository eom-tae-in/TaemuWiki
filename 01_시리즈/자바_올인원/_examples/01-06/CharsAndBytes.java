import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.BreakIterator;
import java.text.Normalizer;
import java.util.HexFormat;

/**
 * 01-06 실습 1 — 글자 → 번호(코드 포인트) → 바이트
 * 실행: java CharsAndBytes.java
 */
public class CharsAndBytes {
    static final HexFormat HEX = HexFormat.ofDelimiter(" ");

    static int graphemes(String s) {               // 사람 눈에 보이는 글자 수
        BreakIterator it = BreakIterator.getCharacterInstance();
        it.setText(s);
        int n = 0;
        while (it.next() != BreakIterator.DONE) n++;
        return n;
    }

    public static void main(String[] args) {
        // ① 문자는 번호예요
        System.out.println("① 'A' = " + (int) 'A' + ",  'a' = " + (int) 'a' + ",  '0' = " + (int) '0'
                + ",  (char) ('A' + 1) = " + (char) ('A' + 1));

        // ② 글자마다: 코드 포인트, UTF-8 바이트, UTF-16 바이트, MS949(한국어 윈도) 바이트
        Charset ms949 = Charset.forName("MS949");
        for (String s : new String[]{"A", "가", "😀"}) {
            int cp = s.codePointAt(0);
            System.out.printf("② %s  U+%04X  UTF-8 [%s]  UTF-16 [%s]%s%n", s, cp,
                    HEX.formatHex(s.getBytes(StandardCharsets.UTF_8)),
                    HEX.formatHex(s.getBytes(StandardCharsets.UTF_16BE)),
                    ms949.newEncoder().canEncode(s) ? "  MS949 [" + HEX.formatHex(s.getBytes(ms949)) + "]" : "  MS949 (담을 수 없음)");
        }

        // ③ 길이를 세는 여러 방법 (é는 한 글자짜리와, e + 악센트 기호 두 개를 합친 것 두 가지)
        String[][] samples = {{"Java", "Java"}, {"자바", "자바"}, {"😀", "😀"}, {"가족 이모지", "👨‍👩‍👧"},
                              {"é (한 덩어리)", "\u00E9"}, {"é (e + ◌́)", "e\u0301"}};
        for (String[] sample : samples) {
            String s = sample[1];
            System.out.printf("③ %-12s length()=%d  codePointCount=%d  눈에 보이는 글자=%d  UTF-8 바이트=%d%n",
                    sample[0], s.length(), s.codePointCount(0, s.length()), graphemes(s),
                    s.getBytes(StandardCharsets.UTF_8).length);
        }

        // ④ 이모지를 char로 쪼개면 반쪽(서로게이트)이 나와요
        String smile = "😀";
        System.out.printf("④ charAt(0) = U+%04X, charAt(1) = U+%04X, isHighSurrogate = %b%n",
                (int) smile.charAt(0), (int) smile.charAt(1), Character.isHighSurrogate(smile.charAt(0)));
        System.out.println("   \"A😀\".substring(0, 2) = [" + "A😀".substring(0, 2) + "]  ← 반쪽만 잘림");
        System.out.println("   new StringBuilder(\"A😀\").reverse() = " + new StringBuilder("A😀").reverse());

        // ⑤ 같은 "한글"도 조합형(NFC)과 분해형(NFD)이 있어요 — 맥에서 만든 파일 이름 문제
        String nfc = "한글";
        String nfd = Normalizer.normalize(nfc, Normalizer.Form.NFD);
        System.out.println("⑤ NFC length=" + nfc.length() + ", NFD length=" + nfd.length()
                + ", equals=" + nfc.equals(nfd)
                + ", NFC로 맞추면 equals=" + nfc.equals(Normalizer.normalize(nfd, Normalizer.Form.NFC)));

        // ⑥ 이 JVM의 기본 문자 집합
        System.out.println("⑥ Charset.defaultCharset() = " + Charset.defaultCharset()
                + ",  stdout.encoding = " + System.getProperty("stdout.encoding"));
    }
}
