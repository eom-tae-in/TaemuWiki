import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** 11-18 퀴즈 1(C가 컴파일되는지)·퀴즈 2 확인용 */
public class Quiz {
    static List<String> c(List<Path> paths) {
        return paths.stream().map(p -> {
            try { return Files.readString(p); }
            catch (IOException e) { throw new UncheckedIOException(e); }
        }).toList();
    }

    public static void main(String[] args) {
        System.out.println("퀴즈 1 C: 빈 목록 → " + c(List.of()));
        int[] n = {0};
        boolean b = Stream.of(5, 8, 3, 10).filter(x -> { n[0]++; return x > 6; }).findFirst().isPresent();
        System.out.println("퀴즈 2: " + b + " " + n[0]);
    }
}
