package api;

/** 서비스 인터페이스 — 구현은 다른 JAR(공급자)이 제공해요 */
public interface Greeter {
    String greet(String name);
}
