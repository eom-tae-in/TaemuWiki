/** char는 "글자"이기 전에 16비트 부호 없는 정수예요 */
public class CharBasics {
    public static void main(String[] args) {
        char c = 'A';
        System.out.println("① 'A' + 1 = " + ('A' + 1) + ", (char)('A' + 1) = " + (char) ('A' + 1));
        c++;                                                     // 복합 대입·증감은 자동으로 캐스팅
        System.out.println("② c++ 뒤 c = " + c + ", 범위 " + (int) Character.MIN_VALUE + " ~ " + (int) Character.MAX_VALUE);
        System.out.println("③ \"\" + 'a' + 'b' = " + ("" + 'a' + 'b') + ", 'a' + 'b' + \"\" = " + ('a' + 'b' + ""));

        // Character의 판정은 "유니코드 전체" 기준이에요
        char[] samples = {'7', '٣', '७', 'Ⅻ', '가', 'ß', ' ', ' ', '\t'};
        for (char ch : samples) {
            System.out.printf("④ %-3s U+%04X  isDigit=%-5b isLetter=%-5b isWhitespace=%-5b isSpaceChar=%-5b numeric=%d%n",
                    "'" + (ch == '\t' ? "\\t" : String.valueOf(ch)) + "'", (int) ch, Character.isDigit(ch),
                    Character.isLetter(ch), Character.isWhitespace(ch), Character.isSpaceChar(ch), Character.getNumericValue(ch));
        }

        // 그래서 숫자 검증을 isDigit으로 하면…
        String arabic = "١٢٣";                                   // 아라비아-인도 숫자 123
        System.out.println("⑤ \"١٢٣\" 모두 isDigit? " + arabic.chars().allMatch(Character::isDigit)
                + ", Integer.parseInt = " + Integer.parseInt(arabic)
                + ", matches(\"\\\\d+\") = " + arabic.matches("\\d+")
                + ", matches(\"[0-9]+\") = " + arabic.matches("[0-9]+")
                + ", (?U)\\d+ = " + arabic.matches("(?U)\\d+"));
    }
}
