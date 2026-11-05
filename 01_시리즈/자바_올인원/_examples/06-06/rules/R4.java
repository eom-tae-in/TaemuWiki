// AutoCloseable.close()는 throws Exception → 숨은 close() 호출의 예외도 처리해야 해요
class R4 {
    void t() { try (AutoCloseable r = () -> {}) { } }
}
