/**
 * 04-04 실습 — 생성자를 하나라도 만들면 기본 생성자는 사라진다
 *   javac NoDefault.java   → error: constructor Item in class Item cannot be applied to given types;
 */
class Item {
    final String name;
    Item(String name) { this.name = name; }
}
class NoDefault {
    Item make() { return new Item(); }   // ← 컴파일 오류 (일부러)
}
