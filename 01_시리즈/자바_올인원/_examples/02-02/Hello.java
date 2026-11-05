/** 02-02 실습 — jlink로 만든 작은 런타임에서 돌려 볼 프로그램 */
public class Hello {
    public static void main(String[] args) {
        System.out.println("안녕, 작은 자바 런타임!");
        System.out.println("실려 있는 모듈: " + ModuleLayer.boot().modules().size() + "개");
    }
}
