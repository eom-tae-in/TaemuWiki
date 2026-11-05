import java.util.*;

/** 시드: 같은 시드면 같은 수열 — 테스트 재현에는 장점, 보안에는 치명적 */
public class Seeds {
    public static void main(String[] args) {
        Random r1 = new Random(42), r2 = new Random(42);
        System.out.println("① 시드 42 두 개: " + r1.ints(5, 0, 100).boxed().toList() + " / " + r2.ints(5, 0, 100).boxed().toList());

        List<String> cards = new ArrayList<>(List.of("A", "B", "C", "D", "E"));
        Collections.shuffle(cards, new Random(7));
        List<String> again = new ArrayList<>(List.of("A", "B", "C", "D", "E"));
        Collections.shuffle(again, new Random(7));
        System.out.println("② 같은 시드로 섞기: " + cards + " / " + again);

        System.out.println("③ 시드 없이 두 번: " + new Random().nextInt(1000) + ", " + new Random().nextInt(1000) + "  (실행할 때마다 달라요)");
    }
}
