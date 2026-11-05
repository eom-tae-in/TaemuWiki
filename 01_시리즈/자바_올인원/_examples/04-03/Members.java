/**
 * 04-03 실습 — 인스턴스 멤버 vs 클래스(static) 멤버
 *   java Members.java
 */
public class Members {
    static class Bungeoppang {
        String filling;              // 인스턴스 필드: 붕어빵마다 하나
        int soldWrong;          // (실수) 판매 수를 인스턴스 필드에 둔 경우
        static int sold;             // 클래스 필드: 가게 전체에 하나

        Bungeoppang(String filling) {
            this.filling = filling;
            soldWrong++;        // 내 칸만 1이 될 뿐
            sold++;                  // 모두가 같은 칸을 올림
        }

        String describe() {          // 인스턴스 메서드: this의 데이터를 씀
            return filling + " 붕어빵 (지금까지 " + sold + "개 판매)";
        }

        static String shopInfo() {   // 클래스 메서드: this가 없음
            // return filling;       // ← 컴파일 오류: non-static variable filling cannot be referenced from a static context
            return "오늘 판매량 " + sold;
        }
    }

    int width = 10;                  // 필드
    void shadow(int width) {         // 매개변수가 필드를 가림
        System.out.println("width = " + width + ", this.width = " + this.width);
    }

    public static void main(String[] args) {
        var a = new Bungeoppang("팥");
        var b = new Bungeoppang("슈크림");
        var c = new Bungeoppang("피자");
        System.out.println(c.describe());
        System.out.println("인스턴스 필드에 센 판매 수: " + c.soldWrong);
        System.out.println("static 필드에 센 판매 수: " + Bungeoppang.sold);
        System.out.println(Bungeoppang.shopInfo());

        Bungeoppang nobody = null;
        System.out.println("null 변수로 static 필드 읽기: " + nobody.sold);   // NPE가 안 남!

        new Members().shadow(99);
    }
}
