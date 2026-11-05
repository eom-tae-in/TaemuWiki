// 자원 변수는 암묵적으로 final: 다시 대입 불가
class R2 {
    static class Res implements AutoCloseable { public void close() {} }
    void t() { try (Res r = new Res()) { r = new Res(); } }
}
