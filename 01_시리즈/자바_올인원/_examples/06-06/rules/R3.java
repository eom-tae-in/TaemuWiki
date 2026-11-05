// JDK 9+ 바깥 변수를 자원으로 쓰려면 effectively final이어야 해요
class R3 {
    static class Res implements AutoCloseable { public void close() {} }
    void t() {
        Res r = new Res();
        r = new Res();
        try (r) { }
    }
}
