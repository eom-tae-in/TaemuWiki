package ch46;

import static kit.Kit.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** 요구 두 가지를 두 방식에 넣고, 정말 도는지 확인한 뒤 달라진 파일을 세요. */
public class AddStep {
    static final Path SRC = Path.of("java/src/main/java/ch46");
    static java.util.Map<String, List<String>> read(String dir) throws Exception {
        try (var all = Files.list(SRC.resolve(dir))) { return all.filter(f -> !f.endsWith("Watch.java")).collect(Collectors.toMap(f -> f.getFileName().toString(), f -> { try { return Files.readAllLines(f).stream().filter(l -> !l.startsWith("package") && !l.strip().startsWith("//#")).toList(); } catch (Exception e) { throw new IllegalStateException(e); } })); }
    }
    static String changed(String before, String after) throws Exception {
        var a = read(before); var b = read(after); long edited = a.keySet().stream().filter(k -> !a.get(k).equals(b.get(k))).count(), added = b.keySet().stream().filter(k -> !a.containsKey(k)).count();
        return "고침 " + edited + ", 새로 " + added;
    }
    static void must(boolean ok) { if (!ok) throw new IllegalStateException("바꾼 코드가 기대대로 돌지 않아요"); }
    public static void main(String[] args) throws Exception {
        for (String id : List.of("R1 열림", "R2 거절", "R4 돈없음")) {
            var a = new Parts(); new ch46.centraldeposit.Flow(a).start(id);
            var b = new Parts(); var bus = new Bus(); var r = new ch46.reactdeposit.Rentals(bus); new ch46.reactdeposit.Bikes(bus, b); new ch46.reactdeposit.Locks(bus, b); new ch46.reactdeposit.Notices(bus, b); new ch46.reactdeposit.Deposits(bus, b); r.start(id);
            must(a.held.equals(b.held) && a.deposit.equals(b.deposit) && a.told.equals(b.told) && a.deposit.isEmpty() == !id.endsWith("열림"));
        }
        var a = new Parts(); new ch46.centralstats.Flow(a).start("R1 열림"); var b = new Parts(); var bus = new Bus(); var r = new ch46.reactstats.Rentals(bus); new ch46.reactstats.Bikes(bus, b); new ch46.reactstats.Locks(bus, b); new ch46.reactstats.Notices(bus, b); new ch46.reactstats.Stats(bus, b); r.start("R1 열림"); must(a.stats == 1 && b.stats == 1);
        int[] w = {40, 20}; row(w, "바뀐 요구", "중앙 조정", "사건 반응");
        row(w, "가운데에 보증금 받기와 돌려주기 넣기", changed("central", "centraldeposit"), changed("react", "reactdeposit"));
        row(w, "다 끝난 뒤 통계 세기", changed("central", "centralstats"), changed("react", "reactstats"));
        say("\n숫자는 파일의 수예요. 네 가지 모두 돌려서 결과를 확인했어요.");
    }
}
