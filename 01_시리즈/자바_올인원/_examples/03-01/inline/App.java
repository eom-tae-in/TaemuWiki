/**
 * 03-01 실습 — 상수 인라이닝 함정
 *   1) javac -d out Config.java App.java && java -cp out App        → 10 10 10
 *   2) Config.java의 10을 모두 20으로 바꾸고 Config.java만 다시 컴파일
 *      javac -d out Config.java && java -cp out App                  → 10 20 20  (!)
 */
public class App {
    public static void main(String[] args) {
        System.out.println(Config.MAX_USERS + " " + Config.MAX_USERS_BOXED + " " + Config.MAX_USERS_RUNTIME);
    }
}
