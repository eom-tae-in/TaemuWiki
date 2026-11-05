/** 텍스트 블록의 들여쓰기 규칙 — 공백은 ·, 줄바꿈은 ⏎로 보여 줘요 */
public class Indent {
    static String show(String s) { return s.replace(" ", "·").replace("\t", "→").replace("\n", "⏎"); }

    public static void main(String[] args) {
        String a = """
            <p>
              hi
            </p>
            """;
        String b = """
            <p>
              hi
            </p>
        """;
        String c = """
            <p>
              hi
            </p>""";
        String d = """
            line with trailing spaces   
            next""";
        String e = """
            title
                indented
            """;
        System.out.println("① 닫는 \"\"\"가 내용과 같은 열 : " + show(a));
        System.out.println("② 닫는 \"\"\"가 4칸 왼쪽     : " + show(b));
        System.out.println("③ 닫는 \"\"\"를 끝에 붙임    : " + show(c));
        System.out.println("④ 줄 끝 공백은 지워짐      : " + show(d));
        System.out.println("⑤ 상대적 들여쓰기는 남음   : " + show(e));

        String mixed = """
		TAB_LINE
        SPACE_LINE
        """;
        System.out.println("⑥ 탭과 공백 섞기         : " + show(mixed));
    }
}
