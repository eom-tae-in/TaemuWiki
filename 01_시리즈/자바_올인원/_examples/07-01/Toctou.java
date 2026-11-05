/** 검사한 뒤에 내용이 바뀐다면? — 불변 String이 보안 검사에 꼭 필요한 이유 */
public class Toctou {
    static boolean allowed(CharSequence path) {          // ① 검사(Time Of Check)
        return path.toString().startsWith("/public/");
    }
    static String open(CharSequence path) {              // ② 사용(Time Of Use)
        return "열기: " + path;
    }
    static String secureOpen(CharSequence path, Runnable between) {
        if (!allowed(path)) return "거부: " + path;
        between.run();                                    // 검사와 사용 사이에 다른 코드(스레드)가 끼어듦
        return open(path);
    }

    public static void main(String[] args) {
        // 가변 문자열(StringBuilder)을 넘기면
        StringBuilder evil = new StringBuilder("/public/readme.txt");
        System.out.println(secureOpen(evil, () -> evil.replace(0, evil.length(), "/etc/passwd")));

        // 불변 String을 넘기면 — 끼어든 코드가 바꿀 방법이 없어요
        String path = "/public/readme.txt";
        System.out.println(secureOpen(path, () -> { /* path를 바꿀 수 없음 */ }));

        // 그래서 안전한 API는 받은 즉시 불변 사본을 만들어 둬요
        StringBuilder evil2 = new StringBuilder("/public/readme.txt");
        String snapshot = evil2.toString();               // 이 시점의 내용으로 고정
        System.out.println(secureOpen(snapshot, () -> evil2.replace(0, evil2.length(), "/etc/passwd")));
    }
}
