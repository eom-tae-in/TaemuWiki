/** 04-02 실습 — 붕어빵 틀(클래스) */
public class Point {
    int x;                  // 필드: 객체마다 하나씩
    int y;

    Point(int x, int y) {   // 생성자: new 할 때 실행
        this.x = x;
        this.y = y;
    }

    double distance() {     // 메서드: 클래스에 하나, 모든 객체가 함께 씀
        return Math.sqrt(x * x + y * y);
    }
}
