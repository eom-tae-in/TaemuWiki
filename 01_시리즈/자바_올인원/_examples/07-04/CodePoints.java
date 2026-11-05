/** 코드 포인트로 다루기: 이모지·옛 한자처럼 char 두 개짜리 글자 */
public class CodePoints {
    public static void main(String[] args) {
        String s = "A😀가𠀀";                               // 𠀀 = U+20000 (CJK 확장 B 한자)

        // ❌ char 단위로 돌면 서로게이트 반쪽이 나와요
        StringBuilder byChar = new StringBuilder();
        for (int i = 0; i < s.length(); i++) byChar.append(String.format("%04X ", (int) s.charAt(i)));
        System.out.println("① char 단위   : " + byChar + " (length=" + s.length() + ")");

        // ✅ 코드 포인트 단위
        StringBuilder byCp = new StringBuilder();
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            byCp.append(String.format("U+%X(%d칸) ", cp, Character.charCount(cp)));
            i += Character.charCount(cp);
        }
        System.out.println("② 코드 포인트 : " + byCp + "(개수=" + s.codePointCount(0, s.length()) + ")");
        System.out.println("③ codePoints(): " + s.codePoints().mapToObj(Character::toString).toList());

        // 코드 포인트 ↔ 문자열
        int smile = 0x1F600;
        System.out.println("④ Character.toString(0x1F600) = " + Character.toString(smile)
                + ", toChars = " + java.util.Arrays.toString(
                        java.util.stream.IntStream.range(0, 2).mapToObj(k -> String.format("%04X", (int) Character.toChars(smile)[k])).toArray())
                + ", isSurrogate('\\uD83D') = " + Character.isSurrogate('\uD83D'));
        System.out.println("⑤ 이름: " + Character.getName(smile) + " / " + Character.getName('가') + " / " + Character.getName(0x20000));
        System.out.println("⑥ 문자 체계: '가'=" + Character.UnicodeScript.of('가') + ", 'ㄱ'=" + Character.UnicodeScript.of('ㄱ')
                + ", 'A'=" + Character.UnicodeScript.of('A') + ", '漢'=" + Character.UnicodeScript.of('漢'));

        // 안전하게 자르기
        String name = "해피😀데이";
        System.out.println("⑦ substring(0,3) = [" + name.substring(0, 3) + "] (반쪽 문자 포함), "
                + "코드 포인트 3개 = [" + name.substring(0, name.offsetByCodePoints(0, 3)) + "]");
        // 이 JDK가 아는 유니코드 버전 — 유니코드 16.0에서 추가된 블록
        System.out.println("⑧ U+1CC00의 블록: " + Character.UnicodeBlock.of(0x1CC00));
    }
}
