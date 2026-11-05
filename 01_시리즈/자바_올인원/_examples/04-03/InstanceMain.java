/**
 * 04-03 실습 — JDK 25의 인스턴스 main: 런처가 객체를 만들어 준다
 *   java InstanceMain.java
 */
class InstanceMain {
    int count = 42;                       // 인스턴스 필드

    void main() {                         // static이 없는 main (JDK 25, JEP 512)
        System.out.println("this = " + this + ", count = " + count);
    }
}
