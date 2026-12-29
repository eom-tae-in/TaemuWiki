import java.util.*;

/** 빈 스택에서 꺼내면? Stack과 ArrayDeque의 예외가 다르다 */
public class EmptyPop {
    static void show(String how, Runnable r) {
        try { r.run(); } catch (RuntimeException e) { System.out.println(how + " → " + e.getClass().getSimpleName()); }
    }
    public static void main(String[] args) {
        show("new Stack<>().pop()", () -> new Stack<String>().pop());
        show("new ArrayDeque<>().pop()", () -> new ArrayDeque<String>().pop());
        System.out.println("new ArrayDeque<>().poll() → " + new ArrayDeque<String>().poll());
        System.out.println("EmptyStackException은 NoSuchElementException의 자식? " + NoSuchElementException.class.isAssignableFrom(EmptyStackException.class));
    }
}
