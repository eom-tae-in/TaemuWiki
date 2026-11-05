// 02-06 — 클래스 안의 인스턴스 main (자바 25)
class InstanceMain {
    String greeting = "인스턴스 main에서 안녕!";

    void main() {                       // static도 public도 없어요
        IO.println(greeting);           // 그래서 필드를 바로 쓸 수 있어요
    }
}
