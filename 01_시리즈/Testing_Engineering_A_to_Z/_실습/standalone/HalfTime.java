import java.nio.file.*;
import java.util.*;

/** 시간을 절반으로 줄일 때 무엇을 남길까요? 고를 수 있는 모든 묶음을 세어 봐요.
 *  java HalfTime.java 표.txt [꼭 잡아야 하는 결함…] */
public class HalfTime {
    record Check(String name, int seconds, Set<String> catches) {}

    public static void main(String[] args) throws Exception {
        var lines = Files.readAllLines(Path.of(args[0])).stream().filter(l -> l.contains(", ")).toList();
        String[] head = lines.getFirst().split(", ");
        var checks = new ArrayList<Check>();
        for (String l : lines.subList(1, lines.size())) {
            String[] c = l.split(", "); var catches = new LinkedHashSet<String>();
            for (int i = 2; i < c.length; i++) if (c[i].equals("잡음")) catches.add(head[i]);
            checks.add(new Check(c[0], Integer.parseInt(c[1]), catches));
        }
        int all = checks.stream().mapToInt(Check::seconds).sum(), half = all / 2;
        var must = List.of(args).subList(1, args.length);
        System.out.println("모두 따로 돌리면 " + all + "초, 쓸 수 있는 시간 " + half + "초");
        var full = java.util.stream.IntStream.range(1, 1 << checks.size()).mapToObj(pick -> java.util.stream.IntStream.range(0, checks.size()).filter(i -> (pick >> i & 1) == 1).mapToObj(checks::get).toList())
                .filter(p -> p.stream().flatMap(c -> c.catches().stream()).distinct().count() == head.length - 2).min(Comparator.comparingInt(p -> p.stream().mapToInt(Check::seconds).sum())).orElseThrow();
        System.out.println("모두 잡는 가장 빠른 묶음 " + full.stream().mapToInt(Check::seconds).sum() + "초: " + String.join(", ", full.stream().map(Check::name).toList()));
        // #region choose
        int best = 0; var picks = new ArrayList<List<Check>>();
        for (int pick = 1; pick < 1 << checks.size(); pick++) {
            var some = new ArrayList<Check>(); var caught = new HashSet<String>();
            for (int i = 0; i < checks.size(); i++)
                if ((pick >> i & 1) == 1) some.add(checks.get(i));
            some.forEach(c -> caught.addAll(c.catches()));
            int time = some.stream().mapToInt(Check::seconds).sum();
            if (time > half || !caught.containsAll(must)) continue;
            if (caught.size() < best) continue;
            if (caught.size() > best) { best = caught.size(); picks.clear(); }
            picks.add(some);
        }
        // #endregion
        if (picks.isEmpty()) { System.out.println("시간 안에 다 잡는 묶음이 없어요: " + must); return; }
        System.out.println((must.isEmpty() ? "" : must + "을 꼭 잡으면서 ") + "시간 안에서 가장 많이 잡는 묶음, 결함 " + (head.length - 2) + "개 가운데 " + best + "개");
        picks.sort(Comparator.comparingInt(p -> p.stream().mapToInt(Check::seconds).sum()));
        for (var p : picks.subList(0, Math.min(3, picks.size()))) {
            var missed = new LinkedHashSet<>(List.of(head).subList(2, head.length)); p.forEach(c -> missed.removeAll(c.catches()));
            System.out.println("  " + p.stream().mapToInt(Check::seconds).sum() + "초: " + String.join(", ", p.stream().map(Check::name).toList()) + " / 놓침 " + missed);
        }
    }
}
