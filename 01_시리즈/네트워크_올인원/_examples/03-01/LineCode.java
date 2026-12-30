import java.util.ArrayList;
import java.util.List;

/** 같은 비트를 네 가지 방법으로 전압에 옮겨 그려요. 표준의 신호 그 자체가 아니라 원리만 보여 주는 단순한 모형이에요. */
public class LineCode {
    public static void main(String[] args) {
        String bits = args.length > 0 ? args[0] : "0100100000110001";   // ASCII "H1"
        System.out.println("비트: " + bits + "\n");
        draw("NRZ (1=높음, 0=낮음)", nrz(bits), 4, 2);
        draw("맨체스터 (1=올라감, 0=내려감, 비트 가운데서 항상 변함)", manchester(bits), 2, 2);
        draw("MLT-3 (1이면 다음 높이로, 0이면 그대로)", mlt3(bits), 4, 3);
        draw("PAM4 (두 비트를 높이 네 가지 가운데 하나로)", pam4(bits), 4, 4);
    }

    static List<Integer> nrz(String bits) {
        List<Integer> out = new ArrayList<>();
        for (char b : bits.toCharArray()) out.add(b - '0');
        return out;
    }

    static List<Integer> manchester(String bits) {
        List<Integer> out = new ArrayList<>();
        for (char b : bits.toCharArray()) {
            out.add(b == '1' ? 0 : 1);
            out.add(b == '1' ? 1 : 0);
        }
        return out;
    }

    static List<Integer> mlt3(String bits) {
        int[] cycle = {1, 2, 1, 0};              // 0, +1, 0, -1 순서를 높이 1, 2, 1, 0으로 적었어요
        int at = 0;
        List<Integer> out = new ArrayList<>();
        for (char b : bits.toCharArray()) {
            if (b == '1') at = (at + 1) % 4;
            out.add(cycle[at]);
        }
        return out;
    }

    static List<Integer> pam4(String bits) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i + 1 < bits.length(); i += 2) {
            int two = Integer.parseInt(bits.substring(i, i + 2), 2);
            out.add(two ^ (two >> 1));           // 이웃한 높이끼리 한 비트만 다르게 하는 그레이 부호
        }
        return out;
    }

    static void draw(String name, List<Integer> levels, int width, int height) {
        int changes = 0;
        for (int i = 1; i < levels.size(); i++) if (!levels.get(i).equals(levels.get(i - 1))) changes++;
        System.out.printf("%s%n  기호 %d개, 높이가 바뀐 횟수 %d%n", name, levels.size(), changes);
        for (int h = height - 1; h >= 0; h--) {
            StringBuilder line = new StringBuilder("  ");
            for (int level : levels) line.append((level == h ? "#" : ".").repeat(width));
            System.out.println(line);
        }
        System.out.println();
    }
}
