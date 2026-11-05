// 재정의 메서드는 부모보다 넓은 checked 예외를 던질 수 없어요
import java.io.*;
class Parent { void load() {} }
class Child extends Parent {
    @Override void load() throws IOException {}
}
