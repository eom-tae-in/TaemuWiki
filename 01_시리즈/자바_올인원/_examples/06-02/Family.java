import java.io.*;
import java.util.*;

/** 자주 만나는 예외들의 족보: 부모를 따라 Throwable까지 올라가 보기 */
public class Family {
    static String chain(Class<?> c) {
        List<String> names = new ArrayList<>();
        for (Class<?> k = c; k != Object.class; k = k.getSuperclass()) names.add(k.getSimpleName());
        return String.join(" → ", names);
    }
    static String kind(Class<? extends Throwable> c) {
        if (Error.class.isAssignableFrom(c)) return "Error";
        if (RuntimeException.class.isAssignableFrom(c)) return "unchecked";
        return "checked";
    }
    public static void main(String[] args) {
        List<Class<? extends Throwable>> list = List.of(
            NullPointerException.class, ArrayIndexOutOfBoundsException.class, NumberFormatException.class,
            ArithmeticException.class, ClassCastException.class, IllegalStateException.class,
            UncheckedIOException.class,
            IOException.class, FileNotFoundException.class, InterruptedException.class, ClassNotFoundException.class,
            OutOfMemoryError.class, StackOverflowError.class, NoClassDefFoundError.class,
            ExceptionInInitializerError.class, AssertionError.class);
        for (var c : list) System.out.printf("%-10s %s%n", kind(c), chain(c));
    }
}
