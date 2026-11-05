/**
 * 02-04 실습 1 — Preview 기능 맛보기 (JDK 25: 기본형 패턴, JEP 507 세 번째 Preview)
 *
 *   javac PreviewDemo.java                                    # 오류: Preview 기능
 *   javac --release 25 --enable-preview PreviewDemo.java      # 경고와 함께 컴파일
 *   java --enable-preview PreviewDemo                         # 실행할 때도 켜야 해요
 *   java --enable-preview PreviewDemo.java                    # 소스 파일 바로 실행
 */
public class PreviewDemo {
    public static void main(String[] args) {
        int[] values = {42, 300, -5};
        for (int v : values) {
            // int 값이 byte에 손실 없이 들어가는지 패턴으로 확인 (Preview 문법)
            if (v instanceof byte b) {
                System.out.println(v + " → byte에 들어가요: " + b);
            } else {
                System.out.println(v + " → byte에 안 들어가요");
            }
        }
    }
}
