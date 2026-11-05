/** 시스템 속성 vs 환경 변수 */
public class Env {
    public static void main(String[] args) {
        System.out.println("① java.version   = " + System.getProperty("java.version"));
        System.out.println("   os.name        = " + System.getProperty("os.name"));
        System.out.println("   user.dir       = " + System.getProperty("user.dir"));
        System.out.println("   file.separator = [" + System.getProperty("file.separator") + "], line.separator 길이 " + System.lineSeparator().length());
        System.out.println("② -Dmy.flag 값   = " + System.getProperty("my.flag", "(없음, -Dmy.flag=x로 지정)"));
        System.out.println("③ 환경변수 PATH 길이 = " + (System.getenv("PATH") == null ? "없음" : System.getenv("PATH").length())
                + ", HOME = " + System.getenv().getOrDefault("HOME", "(없음)"));

        // ④ arraycopy: 배열 복사의 저수준 메서드 (System에 있는 게 역사적 이유)
        int[] src = {1, 2, 3, 4, 5}, dst = new int[5];
        System.arraycopy(src, 1, dst, 0, 3);
        System.out.println("④ arraycopy: " + java.util.Arrays.toString(dst));

        // ⑤ identityHashCode: 재정의된 hashCode가 아니라 '객체 고유' 해시
        String a = "x", b = new String("x");
        System.out.println("⑤ a.hashCode()==b.hashCode(): " + (a.hashCode() == b.hashCode())
                + ", identityHashCode 같음: " + (System.identityHashCode(a) == System.identityHashCode(b)));
    }
}
