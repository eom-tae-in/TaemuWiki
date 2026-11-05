public class App {
    public static void main(String[] args) throws Exception {
        try {
            Class.forName("Nope");                         // ① 이름으로 찾기 → checked 예외
        } catch (ClassNotFoundException e) {
            System.out.println("① " + e);
        }
        System.out.println("② " + Price.format(1000));   // 컴파일할 땐 있던 클래스를 실행 중에 사용
    }
}
