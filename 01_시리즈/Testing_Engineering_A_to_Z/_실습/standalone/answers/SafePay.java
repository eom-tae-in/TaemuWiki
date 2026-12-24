import java.util.*;

/** 연습문제 41. 중고 거래의 안심 결제: 끝의 잔액은 같은데 지나온 길이 달라요. */
public class SafePay {
    record Entry(String key, int won) {}
    static final List<Entry> book = new ArrayList<>();

    static void write(String key, int won) { book.add(new Entry(key, won)); }

    public static void main(String[] args) {
        for (String road : List.of("바르게", "두 번 보내고 하나를 되찾음", "수수료를 안 떼고 다른 판매자에게서 뗌")) {
            book.clear();
            write("T1 판매자 S1에게 송금", 30_000);
            switch (road) {
                case "바르게" -> { write("T1 수수료 S1", -900); write("T2 판매자 S2에게 송금", 20_000); write("T2 수수료 S2", -600); }
                case "두 번 보내고 하나를 되찾음" -> { write("T1 판매자 S1에게 송금", 30_000); write("T1 되찾음 S1", -30_000); write("T1 수수료 S1", -900); write("T2 판매자 S2에게 송금", 20_000); write("T2 수수료 S2", -600); }
                default -> { write("T2 판매자 S2에게 송금", 20_000); write("T2 수수료 S2", -1_500); }
            }
            int all = book.stream().mapToInt(Entry::won).sum();
            int s1 = sum("S1"), s2 = sum("S2");
            long sends = book.stream().filter(e -> e.key().equals("T1 판매자 S1에게 송금")).count();
            System.out.println("[" + road + "]");
            System.out.println("  모두 더한 돈 " + won(all) + (all == 48_500 ? " 통과" : " 실패")
                    + " / S1 " + won(s1) + (s1 == 29_100 ? " 통과" : " 실패") + ", S2 " + won(s2) + (s2 == 19_400 ? " 통과" : " 실패")
                    + " / T1 송금 " + sends + "번" + (sends == 1 ? " 통과" : " 실패"));
        }
    }
    static int sum(String who) { return book.stream().filter(e -> e.key().contains(who)).mapToInt(Entry::won).sum(); }
    static String won(int w) { return "%,d원".formatted(w); }
}
