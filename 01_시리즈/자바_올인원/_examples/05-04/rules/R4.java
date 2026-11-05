// 지역 클래스·익명 클래스·람다로 sealed 타입을 구현하려 하면?
sealed interface Task permits Job { void run(); }
final class Job implements Task { public void run() {} }
class R4 {
    void test() {
        final class Local implements Task { public void run() {} }
        Task anon = new Task() { public void run() {} };
        Task lambda = () -> {};
    }
}
