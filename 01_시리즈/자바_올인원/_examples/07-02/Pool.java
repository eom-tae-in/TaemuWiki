/** 문자열 풀: 리터럴·new·intern·상수식 */
public class Pool {
    static final String STATIC_CONST = "va";          // 컴파일 타임 상수
    static String notConst() { return "va"; }

    public static void main(String[] args) {
        String a = "java";
        String b = "java";
        String c = new String("java");

        System.out.println("① a == b            : " + (a == b));
        System.out.println("② a == c            : " + (a == c));
        System.out.println("③ a.equals(c)       : " + a.equals(c));
        System.out.println("④ a == c.intern()   : " + (a == c.intern()));
        System.out.println("⑤ c == c.intern()   : " + (c == c.intern()) + "  ← c 자신은 풀에 안 들어감");

        // 상수식(컴파일 타임 상수)은 javac가 미리 합쳐서 리터럴이 돼요
        final String ja = "ja";                        // final + 상수로 초기화 → 상수 변수
        String jaVar = "ja";                           // 그냥 변수
        System.out.println("⑥ \"ja\" + \"va\"        : " + (a == "ja" + "va"));
        System.out.println("⑦ final ja + \"va\"    : " + (a == ja + "va"));
        System.out.println("⑧ ja + STATIC_CONST  : " + (a == ja + STATIC_CONST));
        System.out.println("⑨ jaVar + \"va\"       : " + (a == jaVar + "va") + "  ← 실행 중에 만든 새 객체");
        System.out.println("⑩ ja + notConst()    : " + (a == ja + notConst()));
        System.out.println("⑪ (jaVar+\"va\").intern(): " + (a == (jaVar + "va").intern()));

        // 풀에 아직 없는 내용이면, intern()은 "그 객체 자신"을 풀에 넣어요(JDK 7+)
        String fresh = new StringBuilder("풀에").append("없던문자열").toString();
        System.out.println("⑫ fresh.intern() == fresh : " + (fresh.intern() == fresh));
        String after = "풀에없던문자열";               // 이 리터럴은 이제 fresh를 가리켜요
        System.out.println("⑬ after == fresh          : " + (after == fresh));

    }
}
