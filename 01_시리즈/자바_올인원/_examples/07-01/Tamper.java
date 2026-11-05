import java.lang.reflect.Field;

/**
 * 리플렉션으로 String 내부를 바꿀 수 있을까?
 *   java -cp out Tamper                                         → 막힘(강한 캡슐화)
 *   java --add-opens java.base/java.lang=ALL-UNNAMED -cp out Tamper → 바뀜, 그리고 재앙
 */
public class Tamper {
    public static void main(String[] args) throws Exception {
        String greeting = "hello";
        int before = greeting.hashCode();                   // 해시를 미리 계산해 캐시해 둠
        boolean shared = Other.literal() == greeting;       // 다른 클래스의 같은 리터럴 = 같은 객체(문자열 풀)

        Field value = String.class.getDeclaredField("value");
        try {
            value.setAccessible(true);
        } catch (RuntimeException e) {
            System.out.println("막힘: " + e.getClass().getSimpleName());
            System.out.println("   " + e.getMessage());
            return;
        }
        byte[] bytes = (byte[]) value.get(greeting);
        bytes[0] = 'j';                                       // 배열 내용을 직접 덮어쓰기

        System.out.println("greeting = " + greeting);
        System.out.println("Other의 \"hello\"(미리 공유됨, 같은 객체? " + shared + ") = " + Other.literal());
        System.out.println("Late의 \"hello\"(바꾼 뒤 처음 사용) = " + Late.literal()
                + ", greeting과 같은 객체? " + (Late.literal() == greeting));
        System.out.println("\"hello\".equals(\"jello\") = " + "hello".equals("jello"));
        System.out.println("hashCode 전/후 = " + before + " / " + greeting.hashCode()
                + " (진짜 \"jello\"의 해시 " + new String(new char[]{'j','e','l','l','o'}).hashCode() + ")");
    }

    static class Other { static String literal() { return "hello"; } }
    static class Late  { static String literal() { return "hello"; } }
}
