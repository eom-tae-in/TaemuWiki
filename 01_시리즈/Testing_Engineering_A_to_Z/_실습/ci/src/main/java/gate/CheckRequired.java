package gate;

import gate.Results.Outcome;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** 빌드의 마지막에 돌아요. 꼭 있어야 할 테스트가 하나라도 통과하지 않았으면 빌드를 막아요. */
public class CheckRequired {
    public static void main(String[] args) throws Exception {
        var ids = Files.readAllLines(Path.of(args[0])).stream().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#")).map(l -> l.split("\\s")[0]).toList();
        var folders = Arrays.stream(args).skip(1).map(Path::of).toList();
        var started = System.getenv("RUN_STARTED");
        var found = Results.required(ids, Results.read(folders, started == null ? null : Instant.parse(started)));
        found.forEach((id, c) -> System.out.println("필수 " + id + ": " + c.outcome().name().replace('_', ' ') + (c.message().isEmpty() ? "" : " (" + c.message() + ")")));
        if (found.values().stream().anyMatch(c -> c.outcome() != Outcome.통과)) {
            System.out.println("필수 테스트가 모두 통과하지 않아서 멈춰요");
            System.exit(1);
        }
    }
}
