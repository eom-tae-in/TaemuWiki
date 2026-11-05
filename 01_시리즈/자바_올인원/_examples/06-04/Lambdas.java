import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/** 람다와 checked 예외: 세 가지 우회 방법 */
public class Lambdas {
    // 방법 ① 감싸서 unchecked로 (JDK의 UncheckedIOException)
    static String readOrWrap(Path p) {
        try { return Files.readString(p); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }

    // 방법 ② 예외를 던질 수 있는 함수형 인터페이스 + 예외 타입 매개변수
    @FunctionalInterface
    interface ThrowingFunction<T, R, E extends Exception> { R apply(T t) throws E; }

    static <T, R, E extends Exception> List<R> mapAll(List<T> in, ThrowingFunction<T, R, E> f) throws E {
        List<R> out = new ArrayList<>();
        for (T t : in) out.add(f.apply(t));
        return out;
    }

    // 방법 ③ 실패를 데이터로 (05-09의 Result)
    sealed interface Result<T> permits Ok, Err {}
    record Ok<T>(T value) implements Result<T> {}
    record Err<T>(Exception error) implements Result<T> {}
    static Result<String> tryRead(Path p) {
        try { return new Ok<>(Files.readString(p)); } catch (IOException e) { return new Err<>(e); }
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("lam");
        Path a = Files.writeString(dir.resolve("a.txt"), "에이");
        Path missing = dir.resolve("없음.txt");
        List<Path> paths = List.of(a, missing);

        try { paths.stream().map(Lambdas::readOrWrap).toList(); }
        catch (UncheckedIOException e) { System.out.println("① 감싼 예외 → 원인: " + e.getCause().getClass().getSimpleName()); }

        try { mapAll(paths, Files::readString); }                        // E = IOException으로 추론 → throws IOException
        catch (IOException e) { System.out.println("② 제네릭 throws로 원래 타입 유지 → " + e.getClass().getSimpleName()); }
        List<Integer> lens = mapAll(List.of("ab", "cde"), String::length); // E = RuntimeException으로 추론 → catch 불필요
        System.out.println("② 예외 없는 람다면 catch 없이도 OK → " + lens);

        paths.stream().map(Lambdas::tryRead).forEach(r -> System.out.println("③ " + switch (r) {
            case Ok<String>(var v) -> "성공: " + v;
            case Err<String>(var e) -> "실패: " + e.getClass().getSimpleName();
        }));

        Files.delete(a); Files.delete(dir);
    }
}
